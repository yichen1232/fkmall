package com.fangkuai.fk.order.controller;

import java.util.Arrays;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.entity.OrderItemEntity;
import com.fangkuai.fk.order.service.OrderItemService;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.vo.OrderCloseVo;
import com.fangkuai.fk.order.vo.OrderDeliveryVo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 订单
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@RestController
@RequestMapping("order/order")
public class OrderController {
    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderItemService orderItemService;


    @GetMapping("/status/{orderSn}")
    public R getOrderStatus(@PathVariable("orderSn") String orderSn){
        OrderEntity order = orderService.getOrderByOrderSn(orderSn);
        return R.ok().setData(order);
    }

    @GetMapping("/listWithItem")
    public R listWithItem(@RequestParam Map<String, Object> params){

        PageUtils page = orderService.queryPageWithItem(params);
        return R.ok().put("page",page);
    }


    /**
     * 管理端列表：给后台（库存工单选订单、订单管理页）用
     *
     * 和 /list 的区别：
     *   1. 不依赖 C 端会员 session —— 见 OrderWebConfig 里对 /order/order/admin/** 的放行，
     *      后台管理端没有商城登录态，走 /list 会被拦截器 302 到 auth.fkmall.work/login.html；
     *   2. 支持 key 模糊搜订单号 / 收货人 / 手机号，按创建时间倒序。
     *
     * 安全提醒：这里没做后台权限校验（本项目 RuoYi 侧走菜单权限），
     * 如果这套网关对外开放，应该在这里加管理员 token 校验。
     */
    @GetMapping("/admin/list")
    public R adminList(@RequestParam Map<String, Object> params){
        PageUtils page = orderService.queryAdminPage(params);
        return R.ok().put("page", page);
    }

    /**
     * 管理端：按订单号查单张订单（选中订单后刷新详情用）
     */
    @GetMapping("/admin/info")
    public R adminInfo(@RequestParam("orderSn") String orderSn){
        return R.ok().setData(orderService.getOrderByOrderSn(orderSn));
    }

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("order:order:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = orderService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("order:order:info")
    public R info(@PathVariable("id") Long id){
		OrderEntity order = orderService.getById(id);

        return R.ok().put("order", order);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("order:order:save")
    public R save(@RequestBody OrderEntity order){
		orderService.save(order);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("order:order:update")
    public R update(@RequestBody OrderEntity order){
		orderService.updateById(order);

        return R.ok();
    }

    /**
     * 删除
     *
     * <p>订单是账目，后台不提供"删除"入口（前端已把按钮去掉）；
     * 这个接口保留给清理测试数据用，正常业务请走 /close。
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("order:order:delete")
    public R delete(@RequestBody Long[] ids){
		orderService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

    /**
     * 后台发货：已付款 -> 已发货
     *
     * <p>POST /order/order/delivery
     * <br>body: {"orderSn":"202612091200001","deliveryCompany":"顺丰","deliverySn":"SF123456","note":"优先发货"}
     */
    @PostMapping("/delivery")
    //@RequiresPermissions("order:order:delivery")
    public R delivery(@Validated @RequestBody OrderDeliveryVo vo) {
        orderService.delivery(vo);

        return R.ok();
    }

    /**
     * 后台关闭订单：待付款 / 已付款 -> 已取消
     *
     * <p>POST /order/order/close   body: {"orderSn":"...","note":"缺货，协商关闭"}
     */
    @PostMapping("/close")
    //@RequiresPermissions("order:order:close")
    public R close(@Validated @RequestBody OrderCloseVo vo) {
        orderService.closeByAdmin(vo);

        return R.ok();
    }

    /**
     * 订单明细（后台详情弹窗用）
     *
     * <p>GET /order/order/items/{orderId}
     */
    @GetMapping("/items/{orderId}")
    //@RequiresPermissions("order:order:list")
    public R items(@PathVariable("orderId") Long orderId) {
        return R.ok().put("items", orderItemService.list(
                new LambdaQueryWrapper<OrderItemEntity>().eq(OrderItemEntity::getOrderId, orderId)));
    }

    /**
     * 近 N 天每日订单数（会员统计页右侧/左侧的订单条形图用）
     *
     * <p>GET /order/order/trend?days=7
     */
    @GetMapping("/trend")
    //@RequiresPermissions("order:order:list")
    public R trend(@RequestParam(value = "days", defaultValue = "7") Integer days) {
        return R.ok().put("data", orderService.trend(days));
    }

    /**
     * 首页看板：订单数 / 销售额（商家还会多返回成本、利润、抽成）
     *
     * <p>GET /order/order/dashboard?range=today|7d|month|lastMonth|year|lastYear
     *
     * <p>商家/管理员视角由网关注入的 X-Merchant-Id 决定，前端传什么都不影响。
     */
    @GetMapping("/dashboard")
    //@RequiresPermissions("order:order:list")
    public R dashboard(@RequestParam(value = "range", defaultValue = "today") String range) {
        return R.ok().put("data", orderService.dashboard(range));
    }

}
