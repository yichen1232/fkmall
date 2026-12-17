package com.fangkuai.fk.order.web;

import com.alipay.api.AlipayApiException;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.fangkuai.fk.order.config.AlipayTemplate;
import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.enume.OrderStatusEnum;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.vo.PayAsyncVo;
import com.fangkuai.fk.order.vo.PayVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.math.BigDecimal;
import java.util.Map;

@Controller
@Slf4j
@RequiredArgsConstructor
public class PayWebController {

    private final AlipayTemplate alipayTemplate;
    private final OrderService orderService;

    /**
     * 去支付宝收银台
     *
     * 两个路径都能进来：
     *   /payOrder    —— PayWebController 原来的写法
     *   /aliPayOrder —— pay.html 第 105 行写的是这个，不兼容就是 404
     * produces = text/html 是必须的：返回的是支付宝收银台的 HTML 表单，浏览器要直接渲染。
     */
    @ResponseBody
    @GetMapping(value = {"/payOrder", "/aliPayOrder"}, produces = "text/html")
    public String payOrder(@RequestParam String orderSn) throws AlipayApiException {
        PayVo payVo = orderService.getOrderPay(orderSn);
        String pay = alipayTemplate.pay(payVo);
        return pay;
    }

    /**
     * 支付完成后的同步跳转页（对应 application.yml 里的 alipay.return_url）
     *
     * 支付宝付完款会把浏览器 302 回来，并带上一串参数：
     *   out_trade_no=订单号 & total_amount=金额 & trade_no=支付宝流水号 & sign=签名 ...
     *
     * 这里做两件事：
     *   1) 主动查一次支付结果，把订单状态纠正成"已付款"（异步 notify 到不了 127.0.0.1，只能靠这个兜底）
     *   2) 渲染 paySuccess.html 给用户看
     */
    @GetMapping("/paySuccess")
    public String paySuccess(@RequestParam(required = false) Map<String, String> params, Model model) {

        String orderSn = params == null ? null : params.get("out_trade_no");
        String totalAmount = params == null ? null : params.get("total_amount");
        String tradeNo = params == null ? null : params.get("trade_no");

        model.addAttribute("orderSn", orderSn);
        model.addAttribute("totalAmount", totalAmount);
        model.addAttribute("tradeNo", tradeNo);

        boolean paid = false;
        String tip = null;

        if (!StringUtils.hasText(orderSn)) {
            tip = "没有拿到订单号（out_trade_no），可能不是从支付宝正常跳回来的。";
        } else {
            OrderEntity order = orderService.getOrderByOrderSn(orderSn);
            if (order == null) {
                tip = "本地没有找到订单 " + orderSn + "，请确认下单是否成功。";
            } else {
                // 订单本来就是已付款，就不用再问支付宝了
                paid = OrderStatusEnum.PAYED.getCode().equals(order.getStatus());

                if (!paid) {
                    try {
                        AlipayTradeQueryResponse query = alipayTemplate.queryPayResult(orderSn);
                        String tradeStatus = query == null ? null : query.getTradeStatus();
                        log.info("主动查询支付结果 orderSn={} success={} tradeStatus={} msg={}",
                                orderSn, query != null && query.isSuccess(), tradeStatus,
                                query == null ? null : query.getSubMsg());

                        if (query != null && query.isSuccess()
                                && ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus))) {
                            /*
                             * 复用异步通知那条落库逻辑：写 payment_info + 改订单状态。
                             * 注意这里会先把订单查一次状态，已经 PAYED 就不会重复进（上面已经判断过）。
                             */
                            PayAsyncVo asyncVo = new PayAsyncVo();
                            asyncVo.setOut_trade_no(orderSn);
                            asyncVo.setTrade_no(query.getTradeNo());
                            asyncVo.setTotal_amount(query.getTotalAmount());
                            /*
                             * sandbox 里 buyer_pay_amount 经常返回 0.00，
                             * 而 handlePayResult 优先用 buyer_pay_amount 记流水，
                             * 0.00 会让 payment_info.total_amount 变成 0 元。
                             * 所以只有大于 0 才传，否则留空让它回退用 total_amount。
                             */
                            String buyerPay = query.getBuyerPayAmount();
                            if (StringUtils.hasText(buyerPay) && new BigDecimal(buyerPay).compareTo(BigDecimal.ZERO) > 0) {
                                asyncVo.setBuyer_pay_amount(buyerPay);
                            }
                            asyncVo.setTrade_status(tradeStatus);
                            asyncVo.setSubject(params.get("subject"));
                            asyncVo.setBody(params.get("subject"));
                            orderService.handlePayResult(asyncVo);
                            paid = true;
                        } else if (!StringUtils.hasText(totalAmount)) {
                            totalAmount = query == null ? null : query.getTotalAmount();
                            model.addAttribute("totalAmount", totalAmount);
                        }
                    } catch (Exception e) {
                        // 查询失败不影响页面展示，用户至少能看到"支付结果确认中"
                        log.warn("主动查询支付结果失败 orderSn={}：{}", orderSn, e.getMessage());
                        tip = "查询支付宝支付结果时出错：" + e.getMessage();
                    }
                }

                if (!paid && tip == null) {
                    tip = "支付宝还没返回支付成功（当前订单状态：" + order.getStatus() + "）。"
                            + "如果你确实付款成功了，稍后刷新本页，或在「我的订单」里查看。";
                }
            }
        }

        model.addAttribute("paid", paid);
        model.addAttribute("tip", tip);
        return "paySuccess";
    }

}
