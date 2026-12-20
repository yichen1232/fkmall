package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * AIGC - 商品推荐卡片
 *
 * <p>工具调用 searchProducts 后，把真实商品转成这个结构：
 * 一方面序列化给大模型做推荐依据，一方面随 SSE cards 事件发给 fk-vue 渲染卡片。
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductCard {

    private Long skuId;

    private String title;

    private String image;

    private BigDecimal price;

    private Boolean hasStock;

    private String brandName;

    private String catalogName;

}
