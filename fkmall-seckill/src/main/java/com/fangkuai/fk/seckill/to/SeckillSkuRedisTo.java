package com.fangkuai.fk.seckill.to;

import com.fangkuai.fk.seckill.vo.SkuInfoVo;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 存进 Redis 的秒杀商品信息（秒杀页/详情页直接读它，不再回表查库）
 *
 * <p>key 大致是：seckill:skus（Hash，field = skuId）、seckill:sessions:场次id（List）等，
 * 具体 key 在 SeckillService 里拼。startTime / endTime 用 Long 存毫秒时间戳，
 * 前端倒计时直接拿数字算，避免 Date 序列化格式不一致。
 *
 * @author fk
 */
@Data
public class SeckillSkuRedisTo {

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

    /**
     * sku 的详细信息（远程调商品服务拿到的）
     */
    private SkuInfoVo skuInfo;

    /**
     * 当前商品秒杀的开始时间（毫秒时间戳）
     */
    private Long startTime;

    /**
     * 当前商品秒杀的结束时间（毫秒时间戳）
     */
    private Long endTime;

    /**
     * 当前商品秒杀的随机码（秒杀地址里带的，防止提前拿到接口直接刷）
     */
    private String randomCode;

}
