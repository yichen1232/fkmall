package com.fangkuai.fk.seckill.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 秒杀场次里的关联商品（一个场次对应多条）
 *
 * <p>字段和优惠券库 fk_sms 的 sms_seckill_sku_relation 表一一对应，
 * 由优惠券服务通过 Feign 返回，前端展示秒杀商品时用。
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillSkuVo {

    private Long id;
    /**
     * 活动 id
     */
    private Long promotionId;
    /**
     * 活动场次 id
     */
    private Long promotionSessionId;
    /**
     * 商品 id
     */
    private Long skuId;
    /**
     * 秒杀价格
     */
    private BigDecimal seckillPrice;
    /**
     * 秒杀总量
     */
    private Integer seckillCount;
    /**
     * 每人限购数量
     */
    private Integer seckillLimit;
    /**
     * 排序
     */
    private Integer seckillSort;

}
