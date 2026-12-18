package com.fangkuai.fk.order.web;

import com.fangkuai.common.exception.NoStockException;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.vo.OrderConfirmVo;
import com.fangkuai.fk.order.vo.OrderSubmitVo;
import com.fangkuai.fk.order.vo.SubmitOrderResponseVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.concurrent.ExecutionException;

@Controller
@RequiredArgsConstructor
public class OrderWebController {

    /**
     * 订单确认页地址（绝对地址，必须带 http://）
     *
     * 【和购物车一样的坑】不能写 redirect:/toTrade。
     * Tomcat 的 sendRedirect 会把「站内相对路径」用本次请求的 Host 补成绝对地址，
     * 而 Spring Cloud Gateway 走 lb:// 转发时 Host 是内网地址，
     * 结果浏览器被带到 http://192.168.125.1:9010/toTrade（没样式、登录态也丢）。
     * 实测对照（同一个服务只改 Host 头）：
     *     Host: 127.0.0.1:19022       -> Location: http://127.0.0.1:19022/cart.html
     *     Host: 192.168.125.1:40000   -> Location: http://192.168.125.1:40000/cart.html
     * 所以写完整绝对 URL，Spring 检测到是绝对地址就原样发出，不经过 Tomcat 那段拼接。
     */
    private static final String TO_TRADE_URL = "https://order.fkmall.work/toTrade";

    private final OrderService orderService;

    @GetMapping("/toTrade")
    public String toTrade(Model model) throws ExecutionException, InterruptedException {
        OrderConfirmVo orderConfirmVo = orderService.confirmOrder();
        /*
         * 这个 key 必须叫 confirmOrderData，不能叫 orderConfirmVo。
         * confirm.html（迁移过来的）里写的是 ${confirmOrderData.xxx}，一共 8 处：
         *   memberAddressVos / items / stocks / count / total / payPrice / orderToken
         * 名字对不上的话，Thymeleaf 取到 null，再访问 .memberAddressVos 就会抛
         *   SpelEvaluationException: EL1007E Property or field cannot be found on null
         * 表现就是 /toTrade 直接 500 + Whitelabel Error Page。
         */
        model.addAttribute("confirmOrderData", orderConfirmVo);
        return "confirm";
    }

    /**
     * 提交订单
     * 路径必须和 confirm.html 里 <form action="https://order.fkmall.work/submitOrder"> 一致
     * （之前写成了 /submirOrder，submit 拼错，表单提交会 404）
     */
    @PostMapping("/submitOrder")
    public String submitOrder(OrderSubmitVo vo, Model model, RedirectAttributes redirectAttributes) {

        SubmitOrderResponseVo responseVo;
        try {
            responseVo = orderService.submitOrder(vo);
        } catch (NoStockException e) {
            /*
             * 锁库存失败时 service 是直接 throw NoStockException 的，
             * 不 catch 的话会被 Spring 转成 500 白页，下面那段 switch 的 case 3 永远走不到。
             */
            redirectAttributes.addFlashAttribute("msg", "下单失败：库存不足，请修改数量后重试");
            return "redirect:" + TO_TRADE_URL;
        }

        if (responseVo.getCode() == 0) {
            model.addAttribute("submitOrderResp", responseVo);
            return "pay";
        } else {
            String msg = "下单失败";
            switch (responseVo.getCode()) {
                case 1: msg += "令牌订单信息过期，请刷新再次提交"; break;
                case 2: msg += "订单商品价格发生变化，请确认后再次提交"; break;
                case 3: msg += "库存锁定失败，商品库存不足"; break;
                // code=4：service 里 addrId 为 null 时提前返回的。
                // 确认页的 addrId 由 JS 从「默认地址」回填，会员没有默认地址时就是空的。
                case 4: msg += "请先选择收货地址（会员没有默认地址时，需要先去后台添加一条并设为默认）"; break;
            }
            redirectAttributes.addFlashAttribute("msg", msg);
            return "redirect:" + TO_TRADE_URL;
        }

    }
}
