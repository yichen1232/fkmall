package com.fangkuai.fk.cart.service;

import com.fangkuai.fk.cart.vo.CartItemVo;
import com.fangkuai.fk.cart.vo.CartVo;

import java.util.List;
import java.util.concurrent.ExecutionException;

public interface CartService  {


    CartItemVo addToCart(Long skuId, Integer num);

    /**
     * 查询购物车里的某一个购物项（Redis 里没有就返回 null）
     */
    CartItemVo getCartItem(Long skuId);

    /**
     * 查询当前用户的整个购物车（登录用户会把临时购物车合并进来）
     */
    CartVo getCart() throws ExecutionException, InterruptedException;

    void clearCart(String cartKey);

    void checkItem(Long skuId, Integer check);

    /**
     * 全选 / 取消全选：把当前用户购物车里所有购物项的 check 统一设成 check（1=选中，0=取消）
     * 旧模板里"全选"按钮没有后端调用（旧 jQuery 只改 DOM，选择器还对不上
     * 当前模板），所以点了既不变色也不改总价。这里补一个真正的接口。
     */
    void checkAll(Integer check);

    void changeItemCount(Long skuId, Integer num);

    void deleteItem(Long skuId);

    List<CartItemVo> getCurrentUserCartItems();

}
