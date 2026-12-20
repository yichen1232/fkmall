package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.service.AigcChatStreamService;
import com.fangkuai.fk.aigc.service.AigcHistoryService;
import com.fangkuai.fk.aigc.support.AigcConversationUtils;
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

import java.util.ArrayList;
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
 * <p>登录用户：会话记忆存 Redis + 保存历史会话记录（aigc:history:{memberId}:{conversationId}）；
 * 游客：只允许当前对话，记忆在进程内，不保存历史会话记录。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AigcChatStreamServiceImpl implements AigcChatStreamService {

    private final ChatClient aigcChatClient;

    private final ProductTools productTools;

    private final AigcHistoryService aigcHistoryService;

    @Override
    public Flux<AigcStreamEvent> chatStream(AigcChatRequest request, Long memberId) {
        String rawConversationId = AigcConversationUtils.normalize(request.getConversationId());
        String memoryConversationId = memberId != null
                ? AigcConversationUtils.memberConversationId(memberId, rawConversationId)
                : AigcConversationUtils.guestConversationId(rawConversationId);
        String requestId = UUID.randomUUID().toString();
        StringBuilder answer = new StringBuilder();

        return aigcChatClient.prompt()
                .user(request.getMessage())
                .tools(productTools)
                .toolContext(Map.of(ProductTools.REQUEST_ID_KEY, requestId))
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, memoryConversationId))
                .stream()
                .chatResponse()
                .mapNotNull(this::extractDelta)
                .filter(StringUtils::hasText)
                .map(delta -> {
                    answer.append(delta);
                    return AigcStreamEvent.delta(delta);
                })
                .concatWith(Flux.defer(() -> {
                    List<ProductCard> cards = AigcToolResultHolder.remove(requestId);
                    // 只有登录用户才保存历史会话记录
                    if (memberId != null) {
                        try {
                            aigcHistoryService.saveTurn(memberId, rawConversationId,
                                    request.getMessage(), answer.toString(), cards);
                        } catch (Exception e) {
                            log.warn("【AIGC】保存历史会话失败 memberId={}, conversationId={}: {}",
                                    memberId, rawConversationId, e.getMessage());
                        }
                    }

                    List<AigcStreamEvent> tail = new ArrayList<>(2);
                    if (cards != null && !cards.isEmpty()) {
                        tail.add(AigcStreamEvent.cards(rawConversationId, cards));
                    }
                    tail.add(AigcStreamEvent.done(rawConversationId));
                    return Flux.fromIterable(tail);
                }))
                .onErrorResume(ex -> {
                    log.warn("【AIGC】C 端流式对话失败 conversationId={}, msg={}", rawConversationId, ex.getMessage());
                    return Flux.just(AigcStreamEvent.error(rawConversationId, "AI 导购暂时开小差了，请稍后再试"));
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
