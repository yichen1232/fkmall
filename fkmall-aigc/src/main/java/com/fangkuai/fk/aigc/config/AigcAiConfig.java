package com.fangkuai.fk.aigc.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import com.fangkuai.fk.aigc.memory.RedisChatMemoryRepository;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * AIGC - Spring AI 相关 Bean 配置
 *
 * <p>DashScopeChatModel / DashScopeImageModel 由 spring-ai-alibaba-starter-dashscope
 * 自动装配，这里只组装：
 * <ul>
 *   <li>{@link ChatMemory}：按 conversationId 保存最近 N 条消息（先用进程内内存，重启即失效）；</li>
 *   <li>{@link ChatClient}：带系统提示词 + 会话记忆的对话入口。</li>
 * </ul>
 *
 * <p>注意：ChatClient 的提示词、DashScope 的 API Key / 模型都在启动时装配，
 * 修改 Nacos 配置后需要重启服务（kubectl rollout restart deploy/fkmall-aigc）才生效。
 *
 * @author fk
 */
@Configuration
public class AigcAiConfig {

    /**
     * 会话记忆：只保留最近 memory-max-messages 条，避免长会话把 token 打爆。
     * 登录用户（conversationId 以 member: 开头）存 Redis，重启/多实例共享；
     * 游客（guest: 开头）只存进程内内存，不落 Redis，也不会有历史会话记录。
     */
    @Bean
    public ChatMemory chatMemory(AigcProperties properties,
                                 RedisChatMemoryRepository chatMemoryRepository) {
        int maxMessages = properties.getMemoryMaxMessages() > 0 ? properties.getMemoryMaxMessages() : 20;
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(maxMessages)
                .build();
    }

    /**
     * ChatClient：默认带系统提示词和会话记忆 advisor。
     * DashScopeChatModel 的自动装配 Bean 名是 dashscopeChatModel，显式指定避免以后引入
     * 其他 ChatModel（比如 OpenAI 兼容模式）时注入歧义。
     */
    @Bean
    public ChatClient aigcChatClient(@Qualifier("dashscopeChatModel") ChatModel chatModel,
                                     ChatMemory chatMemory,
                                     AigcProperties properties) {
        ChatClient.Builder builder = ChatClient.builder(chatModel)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build());
        if (StringUtils.hasText(properties.getSystemPrompt())) {
            builder.defaultSystem(properties.getSystemPrompt());
        }
        return builder.build();
    }

}
