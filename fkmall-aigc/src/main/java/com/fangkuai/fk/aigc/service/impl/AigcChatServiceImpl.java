package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.service.AigcChatService;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcChatResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * AIGC - 文本对话服务实现
 *
 * <p>走 Spring AI 的 ChatClient，模型是 Nacos 里 spring.ai.dashscope.chat.options.model
 * 配置的百炼通义千问。
 *
 * @author fk
 */
@Service
@RequiredArgsConstructor
public class AigcChatServiceImpl implements AigcChatService {

    private final ChatClient aigcChatClient;

    private final ChatMemory chatMemory;

    @Override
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

    @Override
    public void clearConversation(String conversationId) {
        if (StringUtils.hasText(conversationId)) {
            chatMemory.clear(conversationId.trim());
        }
    }

}
