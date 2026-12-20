package com.fangkuai.fk.aigc.tools;

import com.fangkuai.fk.aigc.feign.SearchFeignClient;
import com.fangkuai.fk.aigc.feign.dto.SearchResultDto;
import com.fangkuai.fk.aigc.feign.dto.SkuProductDto;
import com.fangkuai.fk.aigc.vo.ProductCard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * AIGC - C 端导购商品搜索工具
 *
 * <p>大模型根据用户问题调用 searchProducts，后端真正去 fkmall-search 查 ES，
 * 返回真实商品。模型只能基于这些结果推荐，避免编造商品/价格。
 *
 * <p>商品卡片同时暂存到 {@link AigcToolResultHolder}，对话流结束时随 SSE cards 事件
 * 发给前端渲染可点击的商品卡片。
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductTools {

    /** ToolContext 中传递 requestId 的 key */
    public static final String REQUEST_ID_KEY = "aigcRequestId";

    private static final int TOP_N = 5;

    private final SearchFeignClient searchFeignClient;

    @Tool(description = "按关键词搜索方块商城的真实在售商品，返回 skuId、商品标题、价格、图片、是否有货、品牌、分类。"
            + "当用户想找商品、比较商品、求推荐或问某类商品有什么可选时，必须调用本工具；"
            + "keyword 使用简洁的商品关键词，例如：连衣裙、手机、纸尿裤、蓝牙耳机。")
    public List<ProductCard> searchProducts(
            @ToolParam(description = "商品搜索关键词，例如：连衣裙、手机、纸尿裤、蓝牙耳机") String keyword,
            ToolContext toolContext) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }

        String requestId = null;
        if (toolContext != null && toolContext.getContext() != null) {
            Object value = toolContext.getContext().get(REQUEST_ID_KEY);
            requestId = value == null ? null : value.toString();
        }

        try {
            SearchResultDto result = searchFeignClient.search(keyword.trim(), 1, null);
            List<ProductCard> cards = result == null || result.getProduct() == null
                    ? List.of()
                    : result.getProduct().stream()
                    .filter(Objects::nonNull)
                    .map(this::toCard)
                    .filter(card -> card.getSkuId() != null)
                    .limit(TOP_N)
                    .toList();

            if (requestId != null && !cards.isEmpty()) {
                AigcToolResultHolder.merge(requestId, cards);
            }
            log.info("【AIGC】商品搜索 keyword={}, 返回={}条, requestId={}", keyword, cards.size(), requestId);
            return cards;
        } catch (Exception e) {
            // 检索服务异常时不打断对话：返回空列表，让模型告诉用户暂时没查到，建议换关键词
            log.warn("【AIGC】商品搜索失败 keyword={}: {}", keyword, e.getMessage());
            return List.of();
        }
    }

    private ProductCard toCard(SkuProductDto product) {
        ProductCard card = new ProductCard();
        card.setSkuId(product.getSkuId());
        card.setTitle(stripHtml(product.getSkuTitle()));
        card.setImage(product.getSkuImg());
        card.setPrice(product.getSkuPrice());
        card.setHasStock(product.getHasStock());
        card.setBrandName(product.getBrandName());
        card.setCatalogName(product.getCatalogName());
        return card;
    }

    /** ES 高亮会带 <em>/<b> 标签，卡片和模型都用纯文本标题 */
    private String stripHtml(String text) {
        return text == null ? null : text.replaceAll("<[^>]+>", "").trim();
    }

}
