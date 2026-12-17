package com.fangkuai.fk.search.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.fangkuai.fk.search.constant.EsConstant;
import com.fangkuai.fk.search.constant.SearchSuggestConstant;
import com.fangkuai.fk.search.service.SearchSuggestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 搜索联想 / 热词实现
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchSuggestServiceImpl implements SearchSuggestService {

    private final StringRedisTemplate redis;
    private final ElasticsearchClient client;
    private final ResourceLoader resourceLoader;

    /** 词表文件位置（打进 jar 里也能读，所以用 ResourceLoader 而不是 File） */
    private static final String BASE_WORDS_PATH = "classpath:suggest/base-words.txt";

    /* ======================== 查询 ======================== */

    @Override
    public List<String> suggest(String keyword, Integer limit) {
        String kw = normalize(keyword);
        if (!StringUtils.hasText(kw)) {
            return Collections.emptyList();
        }

        int realLimit = clampLimit(limit, SearchSuggestConstant.DEFAULT_SUGGEST_LIMIT);
        String bucketKey = SearchSuggestConstant.PREFIX_KEY_PREFIX
                + kw.substring(0, Math.min(kw.length(), SearchSuggestConstant.MAX_PREFIX_LENGTH));

        Set<String> candidates;
        try {
            // 多取一些：桶里可能有"同一前缀但不是我要的顺序"的词，过滤后还要够 limit 条
            candidates = redis.opsForZSet().reverseRange(bucketKey, 0, (long) realLimit * 4 - 1);
        } catch (Exception e) {
            log.warn("查询联想词失败，keyword={}：{}", kw, e.getMessage());
            return Collections.emptyList();
        }

        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> result = new LinkedHashSet<>();
        for (String word : candidates) {
            if (!StringUtils.hasText(word) || !word.startsWith(kw)) {
                continue;
            }
            result.add(word);
            if (result.size() >= realLimit) {
                break;
            }
        }

        return new ArrayList<>(result);
    }

    @Override
    public List<String> hotWords(Integer limit) {
        int realLimit = clampLimit(limit, SearchSuggestConstant.DEFAULT_HOT_LIMIT);

        try {
            Set<String> hot = redis.opsForZSet().reverseRange(SearchSuggestConstant.HOT_KEY, 0, realLimit - 1L);
            if (hot != null && !hot.isEmpty()) {
                return new ArrayList<>(hot);
            }
        } catch (Exception e) {
            // Redis 挂了也把兜底词给出去，首页搜索框下面那排不能空着
            log.warn("查询热词失败，用内置兜底词：{}", e.getMessage());
        }

        List<String> fallback = new ArrayList<>();
        for (String word : SearchSuggestConstant.FALLBACK_HOT_WORDS) {
            if (fallback.size() >= realLimit) {
                break;
            }
            fallback.add(word);
        }

        return fallback;
    }

    /* ======================== 写入 ======================== */

    @Override
    public void recordKeyword(String keyword) {
        String kw = normalize(keyword);
        if (!StringUtils.hasText(kw)) {
            return;
        }

        try {
            // 1) 热榜 +1
            redis.opsForZSet().incrementScore(SearchSuggestConstant.HOT_KEY, kw, 1D);

            // 2) 补进各层前缀桶：已有的词只加 1 分（不覆盖词表给的高权重），没有的按 1 分新建
            int maxLen = Math.min(kw.length(), SearchSuggestConstant.MAX_PREFIX_LENGTH);
            for (int len = 1; len <= maxLen; len++) {
                String bucketKey = SearchSuggestConstant.PREFIX_KEY_PREFIX + kw.substring(0, len);
                Double exist = redis.opsForZSet().score(bucketKey, kw);
                if (exist == null) {
                    redis.opsForZSet().add(bucketKey, kw, 1D);
                } else {
                    redis.opsForZSet().incrementScore(bucketKey, kw, 1D);
                }
            }
        } catch (Exception e) {
            // 记录搜索词是"顺手做的事"，失败绝不能影响检索
            log.warn("记录搜索词失败，keyword={}：{}", kw, e.getMessage());
        }
    }

    @Override
    public int rebuild() {
        List<String> baseWords = loadBaseWords();
        Set<String> esWords = loadEsWords();
        Set<ZSetOperations.TypedTuple<String>> hotTuples = loadHotTuples();

        // 先清旧桶，否则删掉的词会永远留在联想里
        int clearedKeys = clearPrefixBuckets();

        Set<String> written = new HashSet<>();
        int count = 0;

        // 1) 内置词表：顺序 = 权重顺序（词表第一行最高，前端联想第一条就是它）
        int index = 0;
        for (String word : baseWords) {
            if (!written.add(word)) {
                continue;
            }
            int score = Math.max(10, SearchSuggestConstant.BASE_SCORE - index++);
            writePrefixes(word, score);
            count++;
        }

        // 2) ES 里的品牌名 / 分类名（ES 没起来时这是空集合，不影响后面的步骤）
        for (String word : esWords) {
            if (!written.add(word)) {
                continue;
            }
            writePrefixes(word, SearchSuggestConstant.ES_WORD_SCORE);
            count++;
        }

        // 3) 用户真实搜索过的词：分数就是被搜次数（封顶 500，别把人工词表全压下去）
        if (hotTuples != null) {
            for (ZSetOperations.TypedTuple<String> tuple : hotTuples) {
                String word = normalize(tuple.getValue());
                if (!StringUtils.hasText(word) || !written.add(word)) {
                    continue;
                }
                Double hotScore = tuple.getScore();
                double score = hotScore == null ? 1D : Math.min(hotScore, 500D);
                writePrefixes(word, score);
                count++;
            }
        }

        redis.opsForValue().set(SearchSuggestConstant.READY_KEY, "1");
        log.info("搜索联想词库重建完成：{} 个词，清理旧桶 {} 个 key", count, clearedKeys);
        return count;
    }

    /**
     * 首次启动灌词。
     *
     * <p>放在 ApplicationReadyEvent 而不是 CommandLineRunner：
     * 端口已经监听了，即使 ES 慢/不可达也只影响词库，不影响服务可用性。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        try {
            if (Boolean.TRUE.equals(redis.hasKey(SearchSuggestConstant.READY_KEY))) {
                return;
            }
            rebuild();
        } catch (Exception e) {
            log.warn("搜索联想词库初始化失败，检索不受影响；可手动 POST /search/web/suggest/rebuild 重试：{}", e.getMessage());
        }
    }

    /* ======================== 内部方法 ======================== */

    /**
     * 归一化：去首尾空白、连续空白压成一个、转小写、超长截断。
     *
     * <p>写入和查询都走这一个方法，保证"存的"和"查的"完全一致。
     */
    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) {
            return "";
        }
        if (text.length() > SearchSuggestConstant.MAX_KEYWORD_LENGTH) {
            text = text.substring(0, SearchSuggestConstant.MAX_KEYWORD_LENGTH);
        }
        return text.toLowerCase(Locale.ROOT);
    }

    private static int clampLimit(Integer limit, int defaultLimit) {
        if (limit == null || limit < 1) {
            return defaultLimit;
        }
        return Math.min(limit, SearchSuggestConstant.MAX_LIMIT);
    }

    /** 把一个词写进它所有的前缀桶（"手套" -> 手 / 手套 两个桶） */
    private void writePrefixes(String word, double score) {
        String normalized = normalize(word);
        if (!StringUtils.hasText(normalized)) {
            return;
        }
        int maxLen = Math.min(normalized.length(), SearchSuggestConstant.MAX_PREFIX_LENGTH);
        for (int len = 1; len <= maxLen; len++) {
            redis.opsForZSet().add(
                    SearchSuggestConstant.PREFIX_KEY_PREFIX + normalized.substring(0, len), normalized, score);
        }
    }

    /** 清空所有前缀桶（SCAN，不能用 KEYS —— 会阻塞 Redis） */
    private int clearPrefixBuckets() {
        String pattern = SearchSuggestConstant.PREFIX_KEY_PREFIX + "*";
        List<String> keys = new ArrayList<>();
        ScanOptions options = ScanOptions.scanOptions().match(pattern).count(500).build();

        try (Cursor<String> cursor = redis.scan(options)) {
            cursor.forEachRemaining(keys::add);
        } catch (Exception e) {
            log.warn("扫描联想词桶失败，跳过清理：{}", e.getMessage());
            return 0;
        }

        if (keys.isEmpty()) {
            return 0;
        }
        redis.delete(keys);
        return keys.size();
    }

    /** 读内置词表：一行一个词，# 开头是注释 */
    private List<String> loadBaseWords() {
        List<String> words = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                resourceLoader.getResource(BASE_WORDS_PATH).getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String word = normalize(trimmed);
                if (StringUtils.hasText(word)) {
                    words.add(word);
                }
            }
        } catch (Exception e) {
            log.warn("读取内置联想词表失败（{}）：{}", BASE_WORDS_PATH, e.getMessage());
        }

        return words;
    }

    /**
     * 从 ES 聚合出品牌名 + 分类名当联想词。
     *
     * <p>这两个字段在 product-mapping.json 里都是 keyword，做 terms 聚合最省事；
     * ES 没起来直接返回空集合，不影响词表灌入。
     */
    private Set<String> loadEsWords() {
        Set<String> words = new LinkedHashSet<>();

        try {
            SearchRequest request = SearchRequest.of(s -> s
                    .index(EsConstant.PRODUCT_INDEX)
                    // 只要聚合结果，不要命中文档
                    .size(0)
                    .aggregations("brand_agg", a -> a.terms(t -> t.field("brandName").size(200)))
                    .aggregations("catalog_agg", a -> a.terms(t -> t.field("catalogName").size(200))));

            SearchResponse<Void> response = client.search(request, Void.class);
            words.addAll(stringKeys(response.aggregations().get("brand_agg")));
            words.addAll(stringKeys(response.aggregations().get("catalog_agg")));
        } catch (Exception e) {
            log.warn("从 ES 聚合品牌/分类名失败，本次重建只用内置词表：{}", e.getMessage());
        }

        return words;
    }

    /** 真实搜索词（带分数），rebuild 时保留下来 */
    private Set<ZSetOperations.TypedTuple<String>> loadHotTuples() {
        try {
            return redis.opsForZSet().reverseRangeWithScores(SearchSuggestConstant.HOT_KEY, 0, 499);
        } catch (Exception e) {
            log.warn("读取热词失败：{}", e.getMessage());
            return Collections.emptySet();
        }
    }

    /** 取 sterms 聚合里的所有 key（和 MallSearchServiceimpl 里同款写法） */
    private static List<String> stringKeys(Aggregate aggregate) {
        if (aggregate == null || !aggregate.isSterms()) {
            return Collections.emptyList();
        }
        List<String> keys = new ArrayList<>();
        for (StringTermsBucket bucket : aggregate.sterms().buckets().array()) {
            String key = bucket.key().stringValue();
            if (StringUtils.hasText(key)) {
                keys.add(key);
            }
        }
        return keys;
    }
}
