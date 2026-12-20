package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.service.AigcChatService;
import com.fangkuai.fk.aigc.support.AigcConversationUtils;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcChatResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

/**
 * AIGC - 文本对话服务实现（调试/通用同步对话接口）
 *
 * <p>该接口不承载 C 端历史会话，统一按游客会话处理（进程内记忆，不落 Redis 历史记录），
 * 避免外部调用方传任意 conversationId 串到登录用户或他人的记忆。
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
        String rawConversationId = AigcConversationUtils.normalize(request.getConversationId());
        String memoryConversationId = AigcConversationUtils.guestConversationId(rawConversationId);

        String answer = aigcChatClient.prompt()
                .user(request.getMessage())
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, memoryConversationId))
                .call()
                .content();

        return new AigcChatResponse(rawConversationId, answer);
    }

    @Override
    public void clearConversation(String conversationId) {
        String rawConversationId = AigcConversationUtils.normalize(conversationId);
        chatMemory.clear(AigcConversationUtils.guestConversationId(rawConversationId));
    }

}
