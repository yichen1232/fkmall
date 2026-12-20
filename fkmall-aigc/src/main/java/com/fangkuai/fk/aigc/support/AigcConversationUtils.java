package com.fangkuai.fk.aigc.support;

import org.springframework.util.StringUtils;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * AIGC - 会话 ID 工具
 *
 * <p>客户端只拿公开的 conversationId（UUID 等），真正落到 Redis 记忆/记录里的 key
 * 要加用户前缀，防止不同用户传同一个 conversationId 串到别人的上下文：
 * <ul>
 *   <li>登录用户：member:{memberId}:{conversationId}（Redis 记忆 + 历史记录）</li>
 *   <li>游客：guest:{conversationId}（只放进程内存，不保存商业会话记录）</li>
 * </ul>
 *
 * @author fk
 */
public final class AigcConversationUtils {

    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private AigcConversationUtils() {
    }

    /**
     * 校验并标准化前端传来的 conversationId；不合法/为空时生成新的 UUID
     */
    public static String normalize(String raw) {
        if (StringUtils.hasText(raw)) {
            String trimmed = raw.trim();
            if (ID_PATTERN.matcher(trimmed).matches()) {
                return trimmed;
            }
        }
        return UUID.randomUUID().toString();
    }

    public static String memberConversationId(Long memberId, String conversationId) {
        return "member:" + memberId + ":" + conversationId;
    }

    public static String guestConversationId(String conversationId) {
        return "guest:" + conversationId;
    }

}
