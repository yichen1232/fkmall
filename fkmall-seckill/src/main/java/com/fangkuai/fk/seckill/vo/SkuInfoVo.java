package com.fangkuai.fk.seckill.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 秒杀服务里用到的 sku 精简信息
 *
 * <p>数据来源：远程调商品服务（fkmall-product）拿 sku 详情，
 * 只保留秒杀页需要展示的字段，避免把整个 SkuInfoEntity 搬过来。
 *
 * @author fk
 */
@Data
public class SkuInfoVo {

    private Long skuId;
    /**
     * spuId
     */
    private Long spuId;
    /**
     * sku 名称
     */
    private String skuName;
    /**
     * sku 介绍描述
     */
    private String skuDesc;
    /**
     * 所属分类 id
     */
    private Long catalogId;
    /**
     * 品牌 id
     */
    private Long brandId;
    /**
     * 默认图片
     */
    private String skuDefaultImg;
    /**
     * 标题
     */
    private String skuTitle;
    /**
     * 副标题
     */
    private String skuSubtitle;
    /**
     * 价格
     */
    private BigDecimal price;
    /**
     * 销量
     */
    private Long saleCount;

}
