package com.fangkuai.fk.aigc.tools;

import com.fangkuai.fk.aigc.vo.ProductCard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AIGC - 工具结果暂存器
 *
 * <p>为什么需要它：多轮工具调用期间，一次对话可能有多次 searchProducts 调用，
 * 工具方法把商品卡片按 requestId 暂存起来，等对话流结束时统一取走，随 SSE cards 事件
 * 返回给前端，避免前端再从模型文本里解析商品。
 *
 * <p>key 是每次对话请求生成的 requestId（通过 ToolContext 传给工具），用完即删；
 * 如果流被取消/异常，由 chatStream 的 doFinally 清理，防止内存泄漏。
 *
 * @author fk
 */
public final class AigcToolResultHolder {

    /** 一次回答最多展示的商品卡片数 */
    public static final int MAX_CARDS = 6;

    private static final Map<String, List<ProductCard>> HOLDER = new ConcurrentHashMap<>();

    private AigcToolResultHolder() {
    }

    /**
     * 合并商品卡片（按 skuId 去重，后调用的结果覆盖先调用的），最多保留 MAX_CARDS 个
     */
    public static void merge(String requestId, List<ProductCard> cards) {
        if (requestId == null || cards == null || cards.isEmpty()) {
            return;
        }
        HOLDER.compute(requestId, (key, old) -> {
            Map<Long, ProductCard> merged = new LinkedHashMap<>();
            if (old != null) {
                old.forEach(card -> merged.put(card.getSkuId(), card));
            }
            cards.forEach(card -> {
                if (card != null && card.getSkuId() != null) {
                    merged.put(card.getSkuId(), card);
                }
            });
            return merged.values().stream().limit(MAX_CARDS).toList();
        });
    }

    /** 取出并删除 */
    public static List<ProductCard> remove(String requestId) {
        if (requestId == null) {
            return List.of();
        }
        List<ProductCard> cards = HOLDER.remove(requestId);
        return cards == null ? List.of() : cards;
    }

    /** 直接清理（异常/取消时兜底） */
    public static void clear(String requestId) {
        if (requestId != null) {
            HOLDER.remove(requestId);
        }
    }

}
