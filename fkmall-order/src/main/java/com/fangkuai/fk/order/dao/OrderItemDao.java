package com.fangkuai.fk.order.dao;

import com.fangkuai.fk.order.entity.OrderItemEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 订单项信息
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@Mapper
public interface OrderItemDao extends BaseMapper<OrderItemEntity> {

    /**
     * 首页看板：按时间区间统计订单数 / 销售额 / 成本
     *
     * <p>为什么按「明细」而不是按「订单」统计：
     * 一个订单可能含多个商户的商品，按订单汇总会把别人的销售额算到商家头上。
     * 销售/成本都在 oms_order_item 上，按明细维度算才准。
     *
     * <p>时间条件走 oms_order.create_time（明细表没有时间列）；
     * 两表用 order_id 关联（历史数据里 order_id 曾为空，已用 order_sn 回填）。
     *
     * <p>merchantId 为 null 表示平台视角（管理员），不加商户条件。
     *
     * <p>成本 = 商品采购成本 + 商家承担的运费：
     * 包邮订单买家不付运费，但这笔运费商家确实花了，不摊进来利润会虚高。
     * 运费已在下单时按实付金额占比分摊到每条明细（oms_order_item.merchant_freight_amount），
     * 所以这里直接和 sku_cost 一起 SUM 就行。
     */
    @Select("<script>"
            + "SELECT COUNT(DISTINCT oi.order_id)                                AS orderCount,"
            + "       IFNULL(SUM(oi.real_amount), 0)                              AS salesAmount,"
            + "       IFNULL(SUM(oi.sku_quantity * IFNULL(oi.sku_cost, 0)"
            + "                  + IFNULL(oi.merchant_freight_amount, 0)), 0)     AS costAmount"
            + "  FROM oms_order_item oi"
            + "  JOIN oms_order o ON o.id = oi.order_id"
            + " WHERE o.create_time &gt;= #{start} AND o.create_time &lt; #{end}"
            + " <if test='merchantId != null'> AND oi.merchant_id = #{merchantId}</if>"
            + "</script>")
    Map<String, Object> sumDashboard(@Param("start") Date start,
                                     @Param("end") Date end,
                                     @Param("merchantId") Long merchantId);

    /**
     * 首页看板：区间内热销商品 Top N
     *
     * <p>按 SKU 聚合（一个 SPU 有多个规格，热销榜看的是具体规格）：
     * 销量降序，销量相同按销售额降序。
     *
     * <p>merchantId 为 null = 管理员看全平台；非 null = 商家只看自己店铺的明细
     * （oms_order_item.merchant_id 在下单时按商品归属写入）。
     *
     * <p>skuName / pic 用 MAX() 取一个：同一 SKU 的历史明细里名称可能被改过，
     * 取任意一条即可（不能直接 select 非聚合列，MySQL ONLY_FULL_GROUP_BY 会报错）。
     */
    @Select("<script>"
            + "SELECT oi.sku_id                                            AS skuId,"
            + "       MAX(IFNULL(oi.sku_name, ''))                         AS skuName,"
            + "       MAX(IFNULL(oi.spu_pic, oi.sku_pic))                  AS pic,"
            + "       SUM(oi.sku_quantity)                                 AS quantity,"
            + "       IFNULL(SUM(oi.real_amount), 0)                       AS amount,"
            + "       COUNT(DISTINCT oi.order_id)                          AS orderCount"
            + "  FROM oms_order_item oi"
            + "  JOIN oms_order o ON o.id = oi.order_id"
            + " WHERE o.create_time &gt;= #{start} AND o.create_time &lt; #{end}"
            + " <if test='merchantId != null'> AND oi.merchant_id = #{merchantId}</if>"
            + " GROUP BY oi.sku_id"
            + " ORDER BY quantity DESC, amount DESC"
            + " LIMIT #{limit}"
            + "</script>")
    List<Map<String, Object>> topProducts(@Param("start") Date start,
                                          @Param("end") Date end,
                                          @Param("merchantId") Long merchantId,
                                          @Param("limit") Integer limit);

}
