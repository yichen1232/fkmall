package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.service.AigcChatStreamService;
import com.fangkuai.fk.aigc.tools.AigcToolResultHolder;
import com.fangkuai.fk.aigc.tools.ProductTools;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcStreamEvent;
import com.fangkuai.fk.aigc.vo.ProductCard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AIGC - C 端智能导购/客服 流式对话服务实现
 *
 * <p>SSE 事件协议：
 * <ul>
 *   <li>delta：模型增量文本</li>
 *   <li>cards：本轮流式过程中 searchProducts 查到的真实商品卡片</li>
 *   <li>done：本轮结束</li>
 *   <li>error：调用失败（已转成可读中文，不把异常堆栈发给前端）</li>
 * </ul>
 *
 * <p>当前会话记忆在进程内存（MessageWindowChatMemory），同一 conversationId 的上下文
 * 仍在内存里；重启/多副本时记忆不共享（后续可换 Redis）。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AigcChatStreamServiceImpl implements AigcChatStreamService {

    private final ChatClient aigcChatClient;

    private final ProductTools productTools;

    @Override
    public Flux<AigcStreamEvent> chatStream(AigcChatRequest request) {
        String conversationId = StringUtils.hasText(request.getConversationId())
                ? request.getConversationId().trim()
                : UUID.randomUUID().toString();
        String requestId = UUID.randomUUID().toString();

        return aigcChatClient.prompt()
                .user(request.getMessage())
                .tools(productTools)
                .toolContext(Map.of(ProductTools.REQUEST_ID_KEY, requestId))
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .chatResponse()
                .mapNotNull(this::extractDelta)
                .filter(StringUtils::hasText)
                .map(AigcStreamEvent::delta)
                .concatWith(Flux.defer(() -> {
                    List<ProductCard> cards = AigcToolResultHolder.remove(requestId);
                    if (cards == null || cards.isEmpty()) {
                        return Flux.just(AigcStreamEvent.done(conversationId));
                    }
                    return Flux.just(
                            AigcStreamEvent.cards(conversationId, cards),
                            AigcStreamEvent.done(conversationId)
                    );
                }))
                .onErrorResume(ex -> {
                    log.warn("【AIGC】C 端流式对话失败 conversationId={}, msg={}", conversationId, ex.getMessage());
                    return Flux.just(AigcStreamEvent.error(conversationId, "AI 导购暂时开小差了，请稍后再试"));
                })
                .doFinally(signalType -> AigcToolResultHolder.clear(requestId));
    }

    /**
     * 取流式分片的增量文本；工具调用分片没有文本时返回 null 跳过
     */
    private String extractDelta(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return null;
        }
        return response.getResult().getOutput().getText();
    }

}
