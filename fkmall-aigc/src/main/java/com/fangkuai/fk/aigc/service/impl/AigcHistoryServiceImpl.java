package com.fangkuai.fk.aigc.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fangkuai.fk.aigc.service.AigcHistoryService;
import com.fangkuai.fk.aigc.support.AigcConversationUtils;
import com.fangkuai.fk.aigc.vo.AigcHistoryMessageVo;
import com.fangkuai.fk.aigc.vo.AigcSessionVo;
import com.fangkuai.fk.aigc.vo.ProductCard;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * AIGC - 登录用户会话记录服务实现（Redis 存储）
 *
 * <p>结构：
 * <ul>
 *   <li>aigc:history:{memberId}:{conversationId} -> List，每条消息 JSON（role/content/products/createTime）</li>
 *   <li>aigc:sessions:{memberId} -> ZSet，member=conversationId，score=最后更新时间毫秒</li>
 * </ul>
 * 只给登录用户存；游客调用 saveTurn 直接跳过。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AigcHistoryServiceImpl implements AigcHistoryService {

    private static final String HISTORY_PREFIX = "aigc:history:";

    private static final String SESSIONS_PREFIX = "aigc:sessions:";

    private static final Duration HISTORY_TTL = Duration.ofDays(30);

    private static final int MAX_SESSIONS = 30;

    private static final int TITLE_MAX_LENGTH = 40;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    private final ChatMemory chatMemory;

    @Override
    public void saveTurn(Long memberId, String conversationId, String question,
                         String answer, List<ProductCard> products) {
        if (memberId == null || !StringUtils.hasText(conversationId)) {
            return;
        }
        long now = System.currentTimeMillis();
        String historyKey = historyKey(memberId, conversationId);
        String sessionsKey = sessionsKey(memberId);
        try {
            if (StringUtils.hasText(question)) {
                HistoryRecord userRecord = new HistoryRecord("user", question, null, now);
                redisTemplate.opsForList().rightPush(historyKey, objectMapper.writeValueAsString(userRecord));
            }
            if (StringUtils.hasText(answer)) {
                List<ProductCard> cardList = products == null || products.isEmpty() ? null : products;
                HistoryRecord assistantRecord = new HistoryRecord("assistant", answer, cardList, now);
                redisTemplate.opsForList().rightPush(historyKey, objectMapper.writeValueAsString(assistantRecord));
            }
            redisTemplate.expire(historyKey, HISTORY_TTL);

            redisTemplate.opsForZSet().add(sessionsKey, conversationId, now);
            redisTemplate.expire(sessionsKey, HISTORY_TTL);
        } catch (Exception e) {
            // 保存历史失败不影响对话结果
            log.warn("【AIGC】保存会话记录失败 memberId={}, conversationId={}: {}",
                    memberId, conversationId, e.getMessage());
        }
    }

    @Override
    public List<AigcSessionVo> listSessions(Long memberId) {
        if (memberId == null) {
            return List.of();
        }
        String sessionsKey = sessionsKey(memberId);
        try {
            Set<ZSetOperations.TypedTuple<String>> tuples =
                    redisTemplate.opsForZSet().reverseRangeWithScores(sessionsKey, 0, MAX_SESSIONS - 1);
            if (tuples == null || tuples.isEmpty()) {
                return List.of();
            }
            List<AigcSessionVo> result = new ArrayList<>(tuples.size());
            for (ZSetOperations.TypedTuple<String> tuple : tuples) {
                String conversationId = tuple.getValue();
                if (!StringUtils.hasText(conversationId)) {
                    continue;
                }
                Long updatedAt = tuple.getScore() == null ? 0L : tuple.getScore().longValue();
                result.add(new AigcSessionVo(conversationId, readTitle(memberId, conversationId), updatedAt));
            }
            return result;
        } catch (Exception e) {
            log.warn("【AIGC】查询会话列表失败 memberId={}: {}", memberId, e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<AigcHistoryMessageVo> listMessages(Long memberId, String conversationId) {
        if (memberId == null || !StringUtils.hasText(conversationId)) {
            return List.of();
        }
        try {
            List<String> rows = redisTemplate.opsForList().range(historyKey(memberId, conversationId), 0, -1);
            if (rows == null || rows.isEmpty()) {
                return List.of();
            }
            List<AigcHistoryMessageVo> result = new ArrayList<>(rows.size());
            for (String row : rows) {
                HistoryRecord record = objectMapper.readValue(row, HistoryRecord.class);
                result.add(new AigcHistoryMessageVo(
                        record.getRole(),
                        record.getContent(),
                        record.getProducts(),
                        record.getCreateTime()));
            }
            return result;
        } catch (Exception e) {
            log.warn("【AIGC】查询会话消息失败 memberId={}, conversationId={}: {}",
                    memberId, conversationId, e.getMessage());
            return List.of();
        }
    }

    @Override
    public void deleteSession(Long memberId, String conversationId) {
        if (memberId == null || !StringUtils.hasText(conversationId)) {
            return;
        }
        try {
            redisTemplate.delete(historyKey(memberId, conversationId));
            redisTemplate.opsForZSet().remove(sessionsKey(memberId), conversationId);
            // 同步清掉 Redis 里的会话记忆，避免删了记录还能接着聊上下文
            chatMemory.clear(AigcConversationUtils.memberConversationId(memberId, conversationId));
        } catch (Exception e) {
            log.warn("【AIGC】删除会话失败 memberId={}, conversationId={}: {}",
                    memberId, conversationId, e.getMessage());
        }
    }

    private String readTitle(Long memberId, String conversationId) {
        try {
            List<String> first = redisTemplate.opsForList()
                    .range(historyKey(memberId, conversationId), 0, 0);
            if (first == null || first.isEmpty()) {
                return "新会话";
            }
            HistoryRecord record = objectMapper.readValue(first.get(0), HistoryRecord.class);
            String content = record.getContent() == null ? "" : record.getContent().replaceAll("\\s+", " ").trim();
            if (content.isEmpty()) {
                return "新会话";
            }
            return content.length() > TITLE_MAX_LENGTH ? content.substring(0, TITLE_MAX_LENGTH) + "…" : content;
        } catch (Exception e) {
            return "新会话";
        }
    }

    private String historyKey(Long memberId, String conversationId) {
        return HISTORY_PREFIX + memberId + ":" + conversationId;
    }

    private String sessionsKey(Long memberId) {
        return SESSIONS_PREFIX + memberId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryRecord {

        /** user / assistant */
        private String role;

        private String content;

        private List<ProductCard> products;

        private Long createTime;

    }

}
