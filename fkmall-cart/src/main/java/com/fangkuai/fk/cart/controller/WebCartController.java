package com.fangkuai.fk.cart.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.cart.service.CartService;
import com.fangkuai.fk.cart.vo.CartItemVo;
import com.fangkuai.fk.cart.vo.CartVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.ExecutionException;

/**
 * 购物车的 JSON 接口（Vue 版用）
 *
 * 老的 CartController 是 @Controller：改数量/选中/删除都是「GET + redirect 回 cart.html」，
 * 那是给整页刷新的 Thymeleaf 页面用的。Vue 侧要的是「调接口 → 自己刷新数据」，
 * 所以这里把同一批 CartService 方法以 JSON 形式再暴露一份，老的 cartList.html 一行不改。
 *
 * 登录态：CartInterceptor 注册在 /**，会从 session（Redis）里取 loginUser、
 * 并给未登录用户发 user-key Cookie（游客购物车）。所以这里的接口不用自己判断用户。
 *
 * 参数用 @RequestParam 而不是 @RequestBody：这些操作都是「一两个标量参数」，
 * 用 query/form 传比塞 JSON 简单，前端 axios.post(url, null, { params }) 就能发。
 */
@RestController
@RequestMapping("/cart/web")
@RequiredArgsConstructor
public class WebCartController {

    private final CartService cartService;

    /** 购物车全量数据（items + 勾选合计，CartVo 的 getter 里已经算好了） */
    @GetMapping("/list")
    public CartVo list() throws ExecutionException, InterruptedException {
        return cartService.getCart();
    }

    /** 顶栏购物车角标用的轻量接口：只返回件数，不拉整辆车 */
    @GetMapping("/count")
    public R count() throws ExecutionException, InterruptedException {
        CartVo cart = cartService.getCart();
        return R.ok()
                .put("countNum", cart.getCountNum())
                .put("countType", cart.getCountType());
    }

    @PostMapping("/add")
    public R add(@RequestParam("skuId") Long skuId,
                 @RequestParam(value = "num", defaultValue = "1") Integer num)
            throws ExecutionException, InterruptedException {
        if (num == null || num < 1) {
            return R.error(400, "数量至少为 1");
        }
        CartItemVo item = cartService.addToCart(skuId, num);
        return R.ok().put("item", item);
    }

    @PostMapping("/check")
    public R check(@RequestParam("skuId") Long skuId,
                   @RequestParam("checked") Integer checked) {
        cartService.checkItem(skuId, checked);
        return R.ok();
    }

    @PostMapping("/checkAll")
    public R checkAll(@RequestParam("checked") Integer checked) {
        cartService.checkAll(checked);
        return R.ok();
    }

    @PostMapping("/count")
    public R changeCount(@RequestParam("skuId") Long skuId,
                         @RequestParam("num") Integer num) {
        if (num == null || num < 1) {
            return R.error(400, "数量至少为 1");
        }
        cartService.changeItemCount(skuId, num);
        return R.ok();
    }

    @PostMapping("/delete")
    public R delete(@RequestParam("skuId") Long skuId) {
        cartService.deleteItem(skuId);
        return R.ok();
    }
}
