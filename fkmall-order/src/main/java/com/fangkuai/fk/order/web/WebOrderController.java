package com.fangkuai.fk.order.web;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.fangkuai.common.exception.NoStockException;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.order.Feign.CartFeignService;
import com.fangkuai.fk.order.config.AlipayTemplate;
import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.entity.OrderItemEntity;
import com.fangkuai.fk.order.enume.OrderStatusEnum;
import com.fangkuai.fk.order.interceptor.LoginUserInterceptor;
import com.fangkuai.fk.order.service.OrderItemService;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.vo.OrderConfirmVo;
import com.fangkuai.fk.order.vo.OrderItemVo;
import com.fangkuai.fk.order.vo.OrderSubmitVo;
import com.fangkuai.fk.order.vo.PayAsyncVo;
import com.fangkuai.fk.order.vo.PayVo;
import com.fangkuai.fk.order.vo.SubmitOrderResponseVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * 订单确认页 + 提交订单的 JSON 接口（Vue 版用）
 *
 * 和老 OrderWebController 完全同一份逻辑：
 *   confirm -> orderService.confirmOrder()
 *   submit  -> orderService.submitOrder(vo)
 * 只是把「model + Thymeleaf 渲染」换成 JSON，老 confirm.html 一行不改、继续可用。
 *
 * ===== 两个必须知道的业务坑（都是这次实测发现的）=====
 *
 * 1) 【价格校验】submitOrder 里是这么比的：
 *        payAmount = 订单总额 + 运费   （运费由 ware 的 getFare 算：手机号最后一位）
 *        payPrice  = 请求里带上来的值
 *        差值 < 0.01 才通过，否则返回 code=2
 *    而 confirmOrder 返回的 OrderConfirmVo.payPrice **只等于商品总额，不含运费**。
 *    所以前端如果直接把 confirm 的 payPrice 传回来，只要运费非 0 就必然 code=2。
 *    本项目的处理：前端额外调 ware 的 /ware/wareinfo/fare 拿到运费，
 *    提交时传「商品总额 + 运费」，和订单服务算出来的 payAmount 完全一致。
 *
 * 2) 【订单令牌】orderToken 是 confirmOrder 时写进 Redis 的一次性令牌（30 分钟），
 *    submitOrder 用 Lua 原子地「比对并删除」。所以：
 *      - 同一张结算页点第二次提交 -> code=1（令牌已用掉）
 *      - 想再下一单必须先重新进结算页拿新令牌
 *    这不是 bug，是防重复提交的正确行为。
 *
 * 依赖服务：submit 会依次用到 cart(取已选商品) + member(地址) + ware(运费/锁库存)，
 * 全都在才能成功；成功后会清空 Redis 里该会员的购物车。
 */
@Slf4j
@RestController
@RequestMapping("/order/web")
@RequiredArgsConstructor
public class WebOrderController {

    private final OrderService orderService;
    private final CartFeignService cartFeignService;
    private final OrderItemService orderItemService;
    private final AlipayTemplate alipayTemplate;

    /**
     * 真实支付宝（沙箱）收银台表单
     *
     * 为什么需要这个接口：老的 `PayWebController` 把 /payOrder 映射在 **根路径**，
     * 而前端开发代理会把 `/api/order/xxx` 剥成 `/order/xxx`，
     * 直接跳 `/api/order/payOrder` 会被改写成 `/order/payOrder` → 404
     * （Spring 的报错是 "No static resource order/payOrder"）。
     *
     * 所以这里在 `/order/web` 下再暴露一份，路径规则和其他 Vue 侧接口一致：
     *   开发：/api/order/web/alipay/{orderSn} -> 剥 /api -> /order/web/alipay/{orderSn}
     *   线上：网关 /api/order/** 同样剥 /api -> 同一个路径
     *
     * 返回的是支付宝收银台的 HTML 表单（内部带自动 submit 脚本），
     * 所以前端必须整页跳转，不能用 axios。produces 必须是 text/html，否则浏览器当纯文本显示。
     *
     * 注意：地址里的 /payOrder 和老的 PayWebController.payOrder 逻辑完全一样，
     * 只是多了一层归属校验，防止拿别人的订单号去生成支付表单。
     */
    @GetMapping(value = "/alipay/{orderSn}", produces = "text/html;charset=UTF-8")
    public String alipayForm(@PathVariable("orderSn") String orderSn) {
        MemberResponseVo member = LoginUserInterceptor.loginUser.get();
        OrderEntity order = orderService.getOrderByOrderSn(orderSn);

        if (order == null) {
            return "<h3>订单不存在：" + orderSn + "</h3>";
        }
        if (member == null || !member.getId().equals(order.getMemberId())) {
            return "<h3>无权支付该订单</h3>";
        }
        if (!OrderStatusEnum.CREATE_NEW.getCode().equals(order.getStatus())) {
            return "<h3>该订单不是待付款状态（status=" + order.getStatus() + "），不能发起支付</h3>";
        }

        try {
            PayVo payVo = orderService.getOrderPay(orderSn);
            return alipayTemplate.pay(payVo);
        } catch (Exception e) {
            log.error("生成支付宝支付表单失败 orderSn={}", orderSn, e);
            return "<h3>生成支付宝支付表单失败：" + e.getMessage() + "</h3>";
        }
    }

    /**
     * 取消订单（C 端）
     *
     * <p>POST /order/web/cancel?orderSn=xxx
     *
     * <p>只允许取消**自己的、待付款(0)** 的订单：
     *   - 归属校验（memberId）必须在服务端做，前端只传订单号；
     *   - 状态由 controller 先挡一次、service 再校验一次，防并发重复取消；
     *   - 取消 = 复用 closeOrder（状态 0 -> 4 + 发 MQ 释放锁定库存），
     *     所以超过 30 分钟的超时关单稍后再跑一次也不会重复释放：状态已经是 4，closeOrder 会直接返回。
     *
     * <p>返回码约定：401 未登录 / 404 订单不存在 / 403 不是本人 / 409 状态不允许 / 500 其它异常。
     */
    @PostMapping("/cancel")
    public R cancel(@RequestParam("orderSn") String orderSn) {
        MemberResponseVo member = LoginUserInterceptor.loginUser.get();
        if (member == null) {
            return R.error(401, "请先登录");
        }
        if (!StringUtils.hasText(orderSn)) {
            return R.error(400, "缺少订单号");
        }

        OrderEntity order = orderService.getOrderByOrderSn(orderSn);
        if (order == null) {
            return R.error(404, "订单不存在：" + orderSn);
        }
        if (!member.getId().equals(order.getMemberId())) {
            return R.error(403, "无权操作该订单");
        }
        if (!OrderStatusEnum.CREATE_NEW.getCode().equals(order.getStatus())) {
            return R.error(409, "只有待付款的订单可以取消");
        }

        try {
            orderService.cancelByMember(orderSn, member.getId());
            return R.ok().put("orderSn", orderSn).put("status", OrderStatusEnum.CANCLED.getCode());
        } catch (IllegalArgumentException e) {
            return R.error(409, e.getMessage());
        } catch (Exception e) {
            log.error("取消订单失败 orderSn={}", orderSn, e);
            return R.error(500, "取消订单失败：" + e.getMessage());
        }
    }

    /**
     * 订单详情（订单 + 订单项）
     *
     * 和「我的订单」一样，必须只让本人看：
     *   order.memberId 必须等于 session 里的登录会员 id，否则返回 403。
     * 老的 `/order/order/info/{id}` 是后台管理用的（按主键查、没有归属校验），不能给 C 端直接用。
     */
    @GetMapping("/detail/{orderSn}")
    public R detail(@PathVariable("orderSn") String orderSn) {
        MemberResponseVo member = LoginUserInterceptor.loginUser.get();
        if (member == null) {
            return R.error(401, "请先登录");
        }

        OrderEntity order = orderService.getOrderByOrderSn(orderSn);
        if (order == null) {
            return R.error(404, "订单不存在：" + orderSn);
        }
        if (!member.getId().equals(order.getMemberId())) {
            return R.error(403, "无权查看该订单");
        }

        List<OrderItemEntity> items = orderItemService.list(
                new LambdaQueryWrapper<OrderItemEntity>().eq(OrderItemEntity::getOrderSn, orderSn));

        return R.ok().put("order", order).put("items", items);
    }

    /** 结算页数据：地址列表 + 已选商品 + 总额 + orderToken */
    @GetMapping("/confirm")
    public OrderConfirmVo confirm() throws ExecutionException, InterruptedException {
        return orderService.confirmOrder();
    }

    /**
     * 提交订单
     *
     * 参数用 @RequestParam：都是标量，前端 axios.post(url, null, { params }) 即可。
     * 不直接收 JSON body 是为了少定义一个和 OrderSubmitVo 重复的 DTO。
     */
    @PostMapping("/submit")
    public R submit(@RequestParam("addrId") Long addrId,
                    @RequestParam("payPrice") BigDecimal payPrice,
                    @RequestParam("orderToken") String orderToken,
                    @RequestParam(value = "payType", defaultValue = "1") Integer payType,
                    @RequestParam(value = "remarks", required = false) String remarks) {

        OrderSubmitVo vo = new OrderSubmitVo();
        vo.setAddrId(addrId);
        vo.setPayPrice(payPrice);
        vo.setOrderToken(orderToken);
        vo.setPayType(payType);
        vo.setRemarks(remarks);

        /*
         * 【空购物车守卫】
         * submitOrder 自己没有校验「已勾选商品是否为空」：购物车空时它会建出一张
         * total_amount=0、只有运费的单子（实测确实发生过，0 元订单 + 1 元运费）。
         * 页面虽然把提交按钮藏了，但接口层必须自己挡，否则直接调接口就能刷空单。
         * 这里先问购物车要一次「已勾选商品」，为空直接拒绝。
         * 注意：这个 feign 依赖请求上下文里的 Cookie，必须在当前请求线程上同步调用。
         */
        try {
            List<OrderItemVo> checkedItems = cartFeignService.getCurrentUserCartItems();
            if (checkedItems == null || checkedItems.isEmpty()) {
                return R.error(400, "购物车里没有已勾选的商品，无法下单");
            }
        } catch (Exception e) {
            // 购物车服务不可用时不在这里拦，交给 submitOrder 自己报错（信息更完整）
        }

        try {
            SubmitOrderResponseVo response = orderService.submitOrder(vo);
            Integer code = response.getCode();
            if (code == null) {
                return R.error(-1, "下单返回异常：code 为空");
            }

            switch (code) {
                case 0: {
                    OrderEntity order = response.getOrder();
                    if (order == null) {
                        return R.error(-1, "下单返回异常：order 为空");
                    }
                    return R.ok()
                            .put("orderSn", order.getOrderSn())
                            .put("payAmount", order.getPayAmount())
                            .put("totalAmount", order.getTotalAmount())
                            .put("freightAmount", order.getFreightAmount());
                }
                case 1:
                    return R.error(1, "订单令牌已失效（30 分钟过期，或这张结算页已经提交过），请刷新结算页重试");
                case 2:
                    return R.error(2, "价格校验失败：商品价格或运费与页面显示不一致，请刷新结算页重试");
                case 4:
                    return R.error(4, "请选择收货地址");
                default:
                    return R.error(code, "下单失败（code=" + code + "）");
            }
        } catch (NoStockException e) {
            // 锁库存失败：service 里是 throw 出来的，事务已经回滚
            return R.error(3, "库存不足：" + e.getMessage());
        } catch (Exception e) {
            return R.error(500, "下单失败：" + e.getMessage());
        }
    }

    /* ============================ 支付（模拟） ============================ */

    /**
     * 支付页数据：订单号 / 应付金额 / 当前状态
     *
     * 真实支付宝流程是 PayWebController 的 /payOrder 返回一段支付宝收银台表单，
     * 再靠异步 notify 回调 /paySuccess 改单 —— 那需要沙箱账号 + 公网可达的回调地址
     * （支付宝要 POST 到你的公网域名，本机 127.0.0.1 收不到）。
     * 所以这里提供一条「模拟支付」通路先把链路跑通。
     */
    @GetMapping("/pay/{orderSn}")
    public R payInfo(@PathVariable("orderSn") String orderSn) {
        OrderEntity order = orderService.getOrderByOrderSn(orderSn);
        if (order == null) {
            return R.error(404, "订单不存在：" + orderSn);
        }
        return R.ok()
                .put("orderSn", order.getOrderSn())
                .put("payAmount", order.getPayAmount())
                .put("status", order.getStatus())
                .put("payType", order.getPayType())
                .put("createTime", order.getCreateTime())
                .put("paid", OrderStatusEnum.PAYED.getCode().equals(order.getStatus()));
    }

    /**
     * 支付结果查询（Vue 支付结果页 /pay/success 用）
     *
     * 支付宝付完款会把浏览器跳回 alipay.return_url，并带上 out_trade_no / trade_no / total_amount。
     * 但异步 notify_url 是 http://127.0.0.1:9010/payed/notify，支付宝服务器访问不到本机，
     * 所以「改订单状态」只能靠同步跳回时**主动查一次**支付宝（官方推荐的异步+主动双保险）。
     *
     * 这段逻辑老 paySuccess.html 里已经有一份（PayWebController.paySuccess，直接渲染页面），
     * 这里只是给 Vue 版补一个 JSON 版本：同样调 alipayTemplate.queryPayResult + orderService.handlePayResult，
     * 不改任何业务逻辑，也不动老页面。
     *
     * 返回：paid（是否已付款）、status（订单当前状态）、tip（没付成功/查不到时的提示）
     */
    @GetMapping("/payResult")
    public R payResult(@RequestParam(value = "out_trade_no", required = false) String outTradeNo,
                       @RequestParam(value = "orderSn", required = false) String orderSn,
                       @RequestParam(value = "subject", required = false) String subject) {

        String sn = StringUtils.hasText(outTradeNo) ? outTradeNo : orderSn;
        if (!StringUtils.hasText(sn)) {
            return R.error(400, "缺少订单号（out_trade_no）");
        }

        OrderEntity order = orderService.getOrderByOrderSn(sn);
        if (order == null) {
            return R.error(404, "本地没有找到订单 " + sn);
        }

        boolean paid = OrderStatusEnum.PAYED.getCode().equals(order.getStatus());
        String tip = null;
        String tradeNo = null;

        if (!paid) {
            try {
                AlipayTradeQueryResponse query = alipayTemplate.queryPayResult(sn);
                String tradeStatus = query == null ? null : query.getTradeStatus();
                log.info("主动查询支付结果 orderSn={} success={} tradeStatus={}",
                        sn, query != null && query.isSuccess(), tradeStatus);

                if (query != null && query.isSuccess()
                        && ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus))) {
                    // 和真正的异步通知同构：走 handlePayResult（写流水 + 改单）
                    PayAsyncVo asyncVo = new PayAsyncVo();
                    asyncVo.setOut_trade_no(sn);
                    asyncVo.setTrade_no(query.getTradeNo());
                    asyncVo.setTotal_amount(query.getTotalAmount());
                    // sandbox 的 buyer_pay_amount 常常是 0.00，只有大于 0 才传，否则回退用 total_amount
                    String buyerPay = query.getBuyerPayAmount();
                    if (StringUtils.hasText(buyerPay) && new BigDecimal(buyerPay).compareTo(BigDecimal.ZERO) > 0) {
                        asyncVo.setBuyer_pay_amount(buyerPay);
                    }
                    asyncVo.setTrade_status(tradeStatus);
                    asyncVo.setSubject(StringUtils.hasText(subject) ? subject : "方块商城订单 " + sn);
                    asyncVo.setBody(asyncVo.getSubject());
                    orderService.handlePayResult(asyncVo);
                    paid = true;
                    tradeNo = query.getTradeNo();
                } else {
                    tip = "支付宝还没返回支付成功（当前订单状态：" + order.getStatus() + "）。"
                            + "如果确实付过款，稍等几秒刷新本页，或去「我的订单」查看。";
                }
            } catch (Exception e) {
                log.warn("主动查询支付结果失败 orderSn={}：{}", sn, e.getMessage());
                tip = "查询支付宝支付结果失败：" + e.getMessage();
            }
        }

        OrderEntity after = paid ? orderService.getOrderByOrderSn(sn) : order;
        return R.ok()
                .put("orderSn", sn)
                .put("paid", paid)
                .put("status", after == null ? null : after.getStatus())
                .put("payAmount", after == null ? null : after.getPayAmount())
                .put("tradeNo", tradeNo)
                .put("tip", tip);
    }

    /**
     * 模拟支付成功
     *
     * 关键点：**不自己写改单 SQL**，而是构造一个和支付宝异步通知同构的 PayAsyncVo，
     * 交给 orderService.handlePayResult(...) —— 也就是真实回调走的那条路。
     * 这样验证的是同一段业务逻辑（写 oms_payment_info 流水 + 改订单状态），
     * 以后接真支付宝只需要换掉"谁来喂这个 PayAsyncVo"。
     *
     * 状态守卫：只有「待付款(0)」才允许支付，避免已取消/已付款的订单被重复改单。
     */
    @PostMapping("/pay/mock")
    public R mockPay(@RequestParam("orderSn") String orderSn) {
        OrderEntity order = orderService.getOrderByOrderSn(orderSn);
        if (order == null) {
            return R.error(404, "订单不存在：" + orderSn);
        }
        if (!OrderStatusEnum.CREATE_NEW.getCode().equals(order.getStatus())) {
            String msg = OrderStatusEnum.CANCLED.getCode().equals(order.getStatus())
                    ? "订单已取消（未付款超时关单），不能再支付"
                    : "订单当前状态不是待付款（status=" + order.getStatus() + "），无需支付";
            return R.error(409, msg);
        }

        PayAsyncVo asyncVo = new PayAsyncVo();
        asyncVo.setOut_trade_no(orderSn);
        asyncVo.setTrade_no("MOCK" + System.currentTimeMillis());
        asyncVo.setTotal_amount(String.valueOf(order.getPayAmount()));
        asyncVo.setBuyer_pay_amount(String.valueOf(order.getPayAmount()));
        asyncVo.setReceipt_amount(String.valueOf(order.getPayAmount()));
        asyncVo.setTrade_status("TRADE_SUCCESS");
        asyncVo.setBody("方块商城 · 模拟支付（未接入支付宝沙箱）");
        asyncVo.setSubject("方块商城订单 " + orderSn);

        try {
            orderService.handlePayResult(asyncVo);
        } catch (Exception e) {
            return R.error(500, "支付处理失败：" + e.getMessage());
        }

        OrderEntity after = orderService.getOrderByOrderSn(orderSn);
        return R.ok()
                .put("orderSn", orderSn)
                .put("tradeNo", asyncVo.getTrade_no())
                .put("status", after == null ? null : after.getStatus());
    }
}
