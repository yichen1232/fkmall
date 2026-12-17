package com.fangkuai.fk.search.constant;

/**
 * 搜索联想 / 热词用到的常量
 *
 * <p>数据结构（全部在 Redis 里，不新建表）：
 * <ul>
 *   <li>{@code search:suggest:prefix:<前 1~6 个字>} —— ZSet，member = 词，score = 权重。
 *       输入"手"就查 {@code search:suggest:prefix:手}，一次 ZREVRANGE 就能拿到候选词。</li>
 *   <li>{@code search:suggest:hot} —— ZSet，member = 真实搜索词，score = 被搜索次数。</li>
 *   <li>{@code search:suggest:ready} —— 标记位：词库已灌过，启动时不用重复灌。</li>
 * </ul>
 *
 * <p>为什么用「前缀分桶」而不是把全部词塞一个 ZSet：
 * 单 ZSet 只能按 score 排序，做不了"以手开头"这种前缀过滤，全量拉回内存再过滤在词量大时会很慢；
 * 分桶后查询是 O(logN + limit)，且桶之间互不影响。
 *
 * @author fk
 */
public class SearchSuggestConstant {

    /** 前缀桶 key 前缀，后面直接拼关键词的前 1~6 个字（中文按 char 切） */
    public static final String PREFIX_KEY_PREFIX = "search:suggest:prefix:";

    /** 真实搜索词热榜（ZSet） */
    public static final String HOT_KEY = "search:suggest:hot";

    /** 词库已就绪标记 */
    public static final String READY_KEY = "search:suggest:ready";

    /**
     * 前缀桶最长按几个字分桶。
     *
     * <p>大于 6 个字的关键词只查前 6 字的桶，再用 startsWith 过滤 ——
     * 词库里超过 6 字的词很少（基本都是商品标题级的长尾），再切深只会让 key 数量翻倍。
     */
    public static final int MAX_PREFIX_LENGTH = 6;

    /** 查询关键词最长多少个字，超过就不查了（防刷） */
    public static final int MAX_KEYWORD_LENGTH = 20;

    /** 联想默认返回条数 */
    public static final int DEFAULT_SUGGEST_LIMIT = 10;

    /** 热词默认返回条数（首页搜索框下面那一排） */
    public static final int DEFAULT_HOT_LIMIT = 6;

    /** 单次最多返回条数，接口层会再夹一次 */
    public static final int MAX_LIMIT = 20;

    /** 基础词表的起始权重：词表第一行最高，往后依次递减 */
    public static final int BASE_SCORE = 1000;

    /** 品牌名 / 分类名（来自 ES 聚合）的权重 */
    public static final int ES_WORD_SCORE = 300;

    /** 词库为空时，热词兜底用的内置词（和前端原来的写死列表一致） */
    public static final String[] FALLBACK_HOT_WORDS = {
            "纸尿裤", "华为手机", "洗衣液", "红酒", "游戏本", "电动牙刷"
    };

    private SearchSuggestConstant() {
    }
}
