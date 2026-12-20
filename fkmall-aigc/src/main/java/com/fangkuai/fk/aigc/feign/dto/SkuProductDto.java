package com.fangkuai.fk.aigc.feign.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 检索服务返回的商品文档（只保留 AI 导购需要展示的字段）
 *
 * <p>对应 fkmall-search 的 SearchResult.product[]（ES 文档 SkuEsModel），
 * 加 @JsonIgnoreProperties 忽略高亮、属性等不用的字段。
 *
 * @author fk
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SkuProductDto {

    private Long skuId;

    private Long spuId;

    /** 命中关键词时可能带 <em>/<b> 高亮标签，给模型/卡片前会去掉标签 */
    private String skuTitle;

    private BigDecimal skuPrice;

    private String skuImg;

    private Boolean hasStock;

    private String brandName;

    private String catalogName;

    private Long saleCount;

}
