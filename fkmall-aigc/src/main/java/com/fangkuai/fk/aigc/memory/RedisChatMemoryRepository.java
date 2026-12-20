package com.fangkuai.fk.aigc.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AIGC - 会话记忆仓库（Spring AI ChatMemoryRepository 实现）
 *
 * <p>登录用户的会话记忆（conversationId 前缀 member:）存 Redis List，
 * key = aigc:memory:{conversationId}，TTL 7 天；服务重启、多副本都能共享。
 * 游客（前缀 guest:）只存当前 JVM 内存，不写 Redis，也不会有历史会话记录。
 *
 * <p>只序列化 user / assistant / system 的文本，工具调用元数据不持久化；
 * 对本项目的导购问答来说记忆里主要是用户问题和助手回答，已经够用。
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    private static final String MEMORY_KEY_PREFIX = "aigc:memory:";

    private static final Duration MEMORY_TTL = Duration.ofDays(7);

    private static final String GUEST_PREFIX = "guest:";

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    /** 游客会话记忆：不落 Redis，重启即清空 */
    private final Map<String, List<Message>> guestStore = new ConcurrentHashMap<>();

    @Override
    public List<String> findConversationIds() {
        List<String> ids = new ArrayList<>(guestStore.keySet());
        try {
            Set<String> keys = redisTemplate.keys(MEMORY_KEY_PREFIX + "*");
            if (keys != null) {
                for (String key : keys) {
                    if (key.length() > MEMORY_KEY_PREFIX.length()) {
                        ids.add(key.substring(MEMORY_KEY_PREFIX.length()));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("【AIGC】查询 Redis 会话记忆列表失败: {}", e.getMessage());
        }
        return ids;
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            return List.of();
        }
        if (conversationId.startsWith(GUEST_PREFIX)) {
            List<Message> messages = guestStore.get(conversationId);
            return messages == null ? List.of() : new ArrayList<>(messages);
        }

        try {
            List<String> rows = redisTemplate.opsForList().range(MEMORY_KEY_PREFIX + conversationId, 0, -1);
            if (rows == null || rows.isEmpty()) {
                return List.of();
            }
            List<Message> messages = new ArrayList<>(rows.size());
            for (String row : rows) {
                StoredMessage stored = objectMapper.readValue(row, StoredMessage.class);
                Message message = toMessage(stored);
                if (message != null) {
                    messages.add(message);
                }
            }
            return messages;
        } catch (Exception e) {
            log.warn("【AIGC】读取 Redis 会话记忆失败 conversationId={}: {}", conversationId, e.getMessage());
            return List.of();
        }
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        if (!StringUtils.hasText(conversationId)) {
            return;
        }
        if (conversationId.startsWith(GUEST_PREFIX)) {
            guestStore.put(conversationId, messages == null ? List.of() : new ArrayList<>(messages));
            return;
        }

        String key = MEMORY_KEY_PREFIX + conversationId;
        try {
            List<String> values = new ArrayList<>();
            if (messages != null) {
                for (Message message : messages) {
                    StoredMessage stored = toStored(message);
                    if (stored != null) {
                        values.add(objectMapper.writeValueAsString(stored));
                    }
                }
            }
            redisTemplate.delete(key);
            if (!values.isEmpty()) {
                redisTemplate.opsForList().rightPushAll(key, values);
                redisTemplate.expire(key, MEMORY_TTL);
            }
        } catch (Exception e) {
            log.warn("【AIGC】保存 Redis 会话记忆失败 conversationId={}: {}", conversationId, e.getMessage());
        }
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        if (!StringUtils.hasText(conversationId)) {
            return;
        }
        if (conversationId.startsWith(GUEST_PREFIX)) {
            guestStore.remove(conversationId);
            return;
        }
        try {
            redisTemplate.delete(MEMORY_KEY_PREFIX + conversationId);
        } catch (Exception e) {
            log.warn("【AIGC】删除 Redis 会话记忆失败 conversationId={}: {}", conversationId, e.getMessage());
        }
    }

    private StoredMessage toStored(Message message) {
        if (message == null || message.getMessageType() == null) {
            return null;
        }
        MessageType type = message.getMessageType();
        if (type != MessageType.USER && type != MessageType.ASSISTANT && type != MessageType.SYSTEM) {
            return null;
        }
        StoredMessage stored = new StoredMessage();
        stored.setRole(type == MessageType.USER ? "user"
                : type == MessageType.ASSISTANT ? "assistant" : "system");
        stored.setContent(message.getText());
        return stored;
    }

    private Message toMessage(StoredMessage stored) {
        if (stored == null || stored.getContent() == null || stored.getRole() == null) {
            return null;
        }
        return switch (stored.getRole()) {
            case "user" -> new UserMessage(stored.getContent());
            case "assistant" -> new AssistantMessage(stored.getContent());
            case "system" -> new SystemMessage(stored.getContent());
            default -> null;
        };
    }

    @Data
    public static class StoredMessage {

        private String role;

        private String content;

    }

}
