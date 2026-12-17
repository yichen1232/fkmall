package com.fangkuai.common.to.mq;

import lombok.Data;

import java.math.BigDecimal;

/**
 * @Description:
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-07-11 16:20
 **/

@Data
public class SeckillOrderTo {

    /**
     * 订单号
     */
    private String orderSn;

    /**
     * 活动场次id
     */
    private Long promotionSessionId;
    /**
     * 商品id
     */
    private Long skuId;
    /**
     * 秒杀价格
     */
    private BigDecimal seckillPrice;

    /**
     * 购买数量
     */
    private Integer num;

    /**
     * 会员ID
     */
    private Long memberId;

    /**
     * 会员用户名（登录名）
     *
     * <p>订单服务建单时直接写进 oms_order.member_username，
     * 否则后台订单列表只能显示「ID 3」这种会员 id，看不出是谁下的单。
     * 秒杀下单时订单服务拿不到会员 session，只能由 seckill 服务从登录态里取好带过来。
     */
    private String memberUsername;


}
