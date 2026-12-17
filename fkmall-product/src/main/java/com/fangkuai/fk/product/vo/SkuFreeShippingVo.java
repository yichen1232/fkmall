package com.fangkuai.fk.product.vo;

import lombok.Data;

/**
 * 单个 SKU 的包邮状态
 *
 * <p>下单前用 SKU 反查它所属 SPU 的包邮开关：
 * 一个订单里所有 SKU 都包邮，这单运费才由商家出。
 */
@Data
public class SkuFreeShippingVo {

    /** SKU ID */
    private Long skuId;

    /** 是否包邮：1 包邮 / 0 不包邮 */
    private Integer freeShipping;
}
