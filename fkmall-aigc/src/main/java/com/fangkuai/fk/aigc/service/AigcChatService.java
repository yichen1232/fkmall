package com.fangkuai.fk.aigc.service;

import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcChatResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * AIGC - 文本对话服务
 *
 * <p>走 Spring AI 的 ChatClient，模型是 Nacos 里 spring.ai.dashscope.chat.options.model
 * 配置的百炼通义千问（默认 qwen-plus）。
 *
 * @author fk
 */
@Service
@RequiredArgsConstructor
public class AigcChatService {

    private final ChatClient aigcChatClient;

    private final ChatMemory chatMemory;

    /**
     * 单轮对话：同一个 conversationId 会自动带上最近若干条历史消息。
     * conversationId 为空时生成一个新的 UUID，并在响应里带回。
     */
    public AigcChatResponse chat(AigcChatRequest request) {
        String conversationId = StringUtils.hasText(request.getConversationId())
                ? request.getConversationId().trim()
                : UUID.randomUUID().toString();

        String answer = aigcChatClient.prompt()
                .user(request.getMessage())
                // MessageChatMemoryAdvisor 从 advisor param 里取会话 ID，决定读写哪段记忆
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();

        return new AigcChatResponse(conversationId, answer);
    }

    /** 清除某个会话的记忆 */
    public void clearConversation(String conversationId) {
        if (StringUtils.hasText(conversationId)) {
            chatMemory.clear(conversationId.trim());
        }
    }

}
