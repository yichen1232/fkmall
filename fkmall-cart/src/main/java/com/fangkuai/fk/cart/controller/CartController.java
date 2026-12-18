package com.fangkuai.fk.cart.controller;

import com.fangkuai.fk.cart.service.CartService;
import com.fangkuai.fk.cart.vo.CartItemVo;
import com.fangkuai.fk.cart.vo.CartVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.concurrent.ExecutionException;

@Slf4j
@Controller
@RequiredArgsConstructor
public class CartController {

    /**
     * 购物车页面地址（绝对地址，必须带 http://）
     *
     * 【为什么不能用 redirect:/cart.html 这种站内相对路径】
     * Tomcat 的 response.sendRedirect() 会把「相对路径」用【本次请求的 Host】拼成绝对地址：
     *     请求 Host = cart.fkmall.work            -> Location: https://cart.fkmall.work/cart.html   ✅
     *     请求 Host = 192.168.125.1:40000（网关转发时改了 Host） -> Location: http://192.168.125.1:40000/cart.html  ❌
     * 而 Spring Cloud Gateway 走 lb:// 转发时，Host 会被换成内网的目标地址，
     * 所以相对重定向在网关后面一定会把浏览器带到内网 IP:端口 上（页面没样式、登录态也丢）。
     *
     * 实测对照（同一个服务，只改 Host 头）：
     *     无 Host 覆盖            -> Location: http://127.0.0.1:19022/cart.html
     *     Host: 192.168.125.1:40000 -> Location: http://192.168.125.1:40000/cart.html
     *
     * 结论：写绝对地址，Spring 检测到是绝对 URL 就原样发出，不再经过 Tomcat 那段拼接逻辑。
     * （原文用绝对地址，漏了 http:// 前缀才被当成相对路径。）
     */
    private static final String CART_PAGE_URL = "https://cart.fkmall.work/cart.html";
    private static final String ADD_TO_CART_SUCCESS_URL = "https://cart.fkmall.work/addToCartSuccess.html";

    private final CartService cartService;

    /**
     * 给订单服务 Feign 调用的接口：返回当前用户选中的购物项（JSON）
     *
     * 【必须加 @ResponseBody】这个类是 @Controller（其他方法都是返回视图名的），
     * 不加 @ResponseBody 的话 Spring 会把返回值 List<CartItemVo> 当成【视图名】去解析模板，
     * 于是报：TemplateInputException: Error resolving template [currentUserCartItems]
     * 订单确认页就会收到 feign.FeignException$InternalServerError: [500]。
     *
     * （另一种写法是把整个类换成 @RestController，但那样别的返回 "cartList" 的方法就不行了。）
     */
    @ResponseBody
    @GetMapping("/currentUserCartItems")
    public List<CartItemVo> getCurrentUserCartItems(){
        return cartService.getCurrentUserCartItems();
    }

    @GetMapping("/deleteItem")
    public String deleteItem(@RequestParam("skuId") Long skuId){
        cartService.deleteItem(skuId);
        return "redirect:" + CART_PAGE_URL;
    }


    @GetMapping("/countItem")
    public String countItem(@RequestParam("skuId") Long skuId,
                            @RequestParam("num") Integer num){
        cartService .changeItemCount(skuId, num);
        return "redirect:" + CART_PAGE_URL;
    }


    @GetMapping("/checkItem")
    public String checkItem(@RequestParam("skuId") Long skuId,
                            @RequestParam("checked") Integer check){
        cartService.checkItem(skuId, check);

        /*
         * 【踩了两个坑后的最终写法】
         * 1) 原代码 "redirect:cart.fkmall.work/cart.html" 少了 http:// —— 被当成相对路径，
         *    浏览器拼成 http://host:port/cart.fkmall.work/cart.html → 404。
         * 2) 改成 "redirect:/cart.html"（站内绝对路径）在【网关后面】仍然会错 ——
         *    Tomcat 会用请求的 Host 把它补成绝对地址，而网关转发时 Host 是内网地址，
         *    于是变成 http://192.168.125.1:40000/cart.html（没样式、丢登录态）。
         * 所以必须写【完整的绝对 URL】，见上面 CART_PAGE_URL 的注释。
         */
        return "redirect:" + CART_PAGE_URL;
    }

    /**
     * 全选 / 取消全选
     *
     * 模板里"全选"这个 checkbox 原本没有任何后端调用（旧网站的 jQuery 只改 DOM，
     * 而且选择器点的是 .check，当前模板的购物项是 .itemChecked，完全对不上），
     * 所以点了既不改颜色也不改总价。补上这个接口后由页面跳转触发，
     * 刷新时 getCart() 重新算 totalAmount 就会跟着变。
     */
    @GetMapping("/checkAll")
    public String checkAll(@RequestParam("checked") Integer checked){
        cartService.checkAll(checked);
        return "redirect:" + CART_PAGE_URL;
    }

    @GetMapping("/cart.html")
    public String cartListPafe(Model model) throws ExecutionException, InterruptedException {
        // 模板 cartList.html 用的是 ${cart.items} / ${cart.totalAmount}，必须真的把 cart 放进 model
        CartVo cart = cartService.getCart();
        model.addAttribute("cart", cart);
        log.debug("购物车查询结果：{}", cart);
        return "cartList";
    }

    // 商品详情页跳的是 /addCartItem?skuId=xx&num=xx（历史路径名），
    // 这里两个路径都接：/addCartItem 兼容现有前端，/addToCart 保留原来的写法。
    // 只写 /addToCart 的话，点"加入购物车"就是 404（Whitelabel Error Page, status=404）。
    @GetMapping({"/addToCart", "/addCartItem"})
    public String addToCart(@RequestParam("skuId") Long skuId,
                            @RequestParam("num") Integer num)
            throws ExecutionException,InterruptedException {
        cartService.addToCart(skuId, num);
        // 同样必须用绝对 URL：相对路径会被 Tomcat 用内网 Host 拼成绝对地址。
        // skuId 直接拼在 URL 上，不再依赖 RedirectAttributes。
        return "redirect:" + ADD_TO_CART_SUCCESS_URL + "?skuId=" + skuId;
    }

    @GetMapping("/addToCartSuccess.html")
    public String addToCartSuccessPage(@RequestParam("skuId") Long skuId, Model model){

        CartItemVo item = cartService.getCartItem(skuId);
        /*
         * 【属性名必须是 cartItem】templates/success.html 里写的是 ${cartItem.image} / ${cartItem.title} ...
         * 原来这里放的是 "item"，模板取不到 -> th:if="${cartItem!=null}" 恒为 false，
         * 加购成功页永远显示"购物车中无此商品"，用户会以为没加进去。
         */
        model.addAttribute("cartItem", item);
        return "success";
    }

}
