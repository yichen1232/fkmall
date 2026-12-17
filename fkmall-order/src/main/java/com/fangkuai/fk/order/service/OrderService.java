package com.fangkuai.fk.order.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.to.mq.SeckillOrderTo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.vo.*;

import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * 订单
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
public interface OrderService extends IService<OrderEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 后台发货：已付款(1) -> 已发货(2)
     *
     * <p>只允许"已付款"状态；发货 = 更新物流信息 + 改状态 + 写一条操作历史。
     *
     * @throws IllegalArgumentException 订单不存在或状态不允许
     */
    void delivery(OrderDeliveryVo vo);

    /**
     * 后台关闭订单：待付款(0) / 已付款(1) -> 已取消(4)
     *
     * <p>未付款的会同时发 MQ 释放锁定库存；已付款的只改状态并记历史，
     * 退款与库存回补要走售后流程（这里不擅自退钱）。
     *
     * @throws IllegalArgumentException 订单不存在或状态不允许
     */
    void closeByAdmin(OrderCloseVo vo);

    /**
     * 近 N 天每日订单数（后台会员统计页的"订单数"条形图用）
     *
     * <p>订单在 fk_oms，会员服务不能跨库查，所以这个口径由订单服务提供。
     * 没有订单的日期也会返回（count = 0），前端画图不用自己补。
     *
     * @return [{ "date": "2026-12-01", "count": 3 }, ...]
     */
    java.util.List<java.util.Map<String, Object>> trend(Integer days);

    /**
     * 首页看板：订单数 / 销售额（+ 商家视角的成本、利润、平台抽成）
     *
     * <p>角色由网关注入的 {@code X-Merchant-Id} 决定（见 common 的 MerchantContext）：
     * <ul>
     *   <li>商家：只统计自己 merchant_id 的明细，返回成本、利润、抽成</li>
     *   <li>管理员：全平台，**不返回**成本/利润/抽成（按需求，这些是商家经营细节）</li>
     * </ul>
     *
     * @param range today / 7d / month / lastMonth / year / lastYear
     */
    java.util.Map<String, Object> dashboard(String range);

    /**
     * 管理端订单查询（库存工单等后台页面选订单用）
     *
     * 和 queryPage 的区别：支持 key 模糊搜订单号/收货人/手机号，并按创建时间倒序。
     * 对应接口在 OrderController#adminList，走了登录拦截器的白名单
     * （后台管理端没有 C 端会员 session，不白名单化会 302 到登录页）。
     */
    PageUtils queryAdminPage(Map<String, Object> params);

    OrderConfirmVo confirmOrder() throws ExecutionException, InterruptedException;

    SubmitOrderResponseVo submitOrder(OrderSubmitVo vo);

    OrderEntity getOrderByOrderSn(String orderSn);

    void closeOrder(OrderEntity orderEntity);

    /**
     * 会员取消订单（C 端）：只能取消自己名下的「待付款」订单
     *
     * <p>内部复用 closeOrder：状态 0 -> 4，并发 MQ 让 ware 释放锁定库存，
     * 同时写一条 oms_order_operate_history 留痕（operate_man = 用户）。
     *
     * @param orderSn  订单号
     * @param memberId 当前登录会员 id（只从 session 取，不能信前端传的）
     * @throws IllegalArgumentException 订单不存在 / 不是本人 / 状态不允许
     */
    void cancelByMember(String orderSn, Long memberId);

    /**
     * 处理支付宝的异步支付通知（验签通过后由 OrderPayedListener 调用）
     * 要做两件事：保存交易流水到 oms_payment_info、把订单状态改成已付款
     *
     * @param asyncVo 支付宝 POST 过来的参数
     * @return 固定返回 "success"，否则支付宝会一直重发通知
     */
    String handlePayResult(PayAsyncVo asyncVo);

    /**
     * 修改订单状态（支付成功后改"已付款"、关单时改"已取消"都用它）
     *
     * <p>status 传 OrderStatusEnum.PAYED 时，会同时把 pay_type / payment_time 落库
     * （等价于 order 表状态更新的那条 SQL）。
     *
     * @param orderSn 订单号
     * @param status  目标状态，见 enume/OrderStatusEnum
     */
    void updateOrderStatus(String orderSn, Integer status);

    /**
     * 其它支付渠道的异步通知（微信等）。当前只接了支付宝，这里是占位实现。
     *
     * @param notifyData 通知报文
     * @return 处理结果
     */
    String asyncNotify(String notifyData);

    PayVo getOrderPay(String orderSn);

    PageUtils queryPageWithItem(Map<String, Object> params);

    void createSeckillOrder(SeckillOrderTo orderTo);
}

