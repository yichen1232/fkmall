package com.fangkuai.fk.cart.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.constant.CartConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.cart.feign.ProductFeignService;
import com.fangkuai.fk.cart.interceptor.CartInterceptor;
import com.fangkuai.fk.cart.service.CartService;
import com.fangkuai.fk.cart.to.UserInfoTo;
import com.fangkuai.fk.cart.vo.CartItemVo;
import com.fangkuai.fk.cart.vo.CartVo;
import com.fangkuai.fk.cart.vo.SkuInfoVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CartServiceimpl implements CartService {

    private final StringRedisTemplate redisTemplate;
    private final ProductFeignService productFeignService;
    private final ThreadPoolExecutor threadPoolExecutor;

    @Override
    public CartItemVo addToCart(Long skuId, Integer num) {
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();

        // 1.购物车里已经有这个 sku：只把数量累加上去，不要用新数据覆盖
        Object cached = cartOps.get(skuId.toString());
        if (cached != null && StringUtils.hasText(cached.toString())) {
            CartItemVo existItem = JSON.parseObject(cached.toString(), CartItemVo.class);
            existItem.setCount(existItem.getCount() + num);
            // StringRedisTemplate 的值序列化器只能存 String，所以这里必须转 JSON 字符串，
            // 直接 put 对象会抛 ClassCastException: CartItemVo cannot be cast to String
            cartOps.put(skuId.toString(), JSON.toJSONString(existItem));
            return existItem;
        }

        // 2.购物车里没有：远程查商品信息，组装一个新的购物项
        CartItemVo cartItemVo = new CartItemVo();

        // 第一个异步任务：sku 基本信息
        CompletableFuture<Void> skuInfoFuture = CompletableFuture.runAsync(() -> {
            R skuInfo = productFeignService.info(skuId);
            SkuInfoVo data = skuInfo.getData("skuInfo", new TypeReference<SkuInfoVo>() {});
            if (data == null) {
                // 远程返回里没有 skuInfo，说明商品服务没查到或者返回了错误码
                throw new RuntimeException("远程查询商品信息失败，skuId=" + skuId + "，返回：" + skuInfo);
            }
            cartItemVo.setCheck(true);
            cartItemVo.setCount(num);
            cartItemVo.setSkuId(skuId);
            cartItemVo.setImage(data.getSkuDefaultImg());
            cartItemVo.setTitle(data.getSkuTitle());
            cartItemVo.setPrice(data.getPrice());
        }, threadPoolExecutor);

        // 第二个异步任务：sku 的销售属性组合（"颜色：黑 内存：64G" 这种）
        CompletableFuture<Void> skuAttrValuesFuture = CompletableFuture.runAsync(() -> {
            List<String> values = productFeignService.getSkusaleAttrValues(skuId);
            cartItemVo.setSkuAttrValues(values);
        }, threadPoolExecutor);

        // 必须等两个任务都完成再写 Redis：runAsync 是"发射后不管"，
        // 不等的话 put 进去的是一个所有字段都为 null 的空壳
        try {
            CompletableFuture.allOf(skuInfoFuture, skuAttrValuesFuture).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("加入购物车被中断，skuId=" + skuId, e);
        } catch (ExecutionException e) {
            // 异步任务里的异常被包在 ExecutionException 里，取 cause 才看得到真正原因
            log.error("加入购物车失败，skuId={}", skuId, e.getCause());
            throw new RuntimeException("加入购物车失败：" + e.getCause().getMessage(), e.getCause());
        }

        cartOps.put(skuId.toString(), JSON.toJSONString(cartItemVo));
        return cartItemVo;
    }

    @Override
    public CartItemVo getCartItem(Long skuId) {
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();
        Object value = cartOps.get(skuId.toString());
        if (value == null || !StringUtils.hasText(value.toString())) {
            return null;
        }
        return JSON.parseObject(value.toString(), CartItemVo.class);
    }

    @Override
    public CartVo getCart() throws ExecutionException,InterruptedException{
        UserInfoTo userInfoTo = getUserInfo();
        CartVo cartVo = new CartVo();

        if (userInfoTo.getUserId() != null) {
            // 登录用户：先把临时购物车（未登录时按 user-key 存的那份）合并过来
            String tempCartKey = getCartKey(userInfoTo.getUserKey());
            List<CartItemVo> tempCartItems = getCartItems(tempCartKey);
            if (!CollectionUtils.isEmpty(tempCartItems)) {
                for (CartItemVo item : tempCartItems) {
                    // addToCart 会自动按 skuId 累加，所以合并是"同商品数量相加"
                    addToCart(item.getSkuId(), item.getCount());
                }
                // 合并完把临时购物车删掉，否则下次登录还会重复合并
                clearCart(tempCartKey);
            }
            cartVo.setItems(getCartItems(getCartKey(userInfoTo.getUserId().toString())));
        } else {
            // 未登录：只查临时购物车
            cartVo.setItems(getCartItems(getCartKey(userInfoTo.getUserKey())));
        }

        return cartVo;
    }

    /**
     * 获取购物车在 Redis 里的 key
     * 登录用户用 userId，游客用浏览器里的 user-key，前缀统一用 common 里的 CartConstant.CART_PREFIX
     */
    private String getCartKey(String id) {
        return CartConstant.CART_PREFIX + id;
    }

    /**
     * 取出当前用户信息
     *
     * 这里拿到 null 基本只有一个原因：CartInterceptor 没有注册到 MVC（fkmallWebConfig 里 addInterceptors），
     * 直接抛一个能看懂的错误，比后面在 userInfoTo.getUserId() 上 NPE 好排查得多。
     */
    private UserInfoTo getUserInfo() {
        UserInfoTo userInfoTo = CartInterceptor.threadLocal.get();
        if (userInfoTo == null) {
            throw new IllegalStateException("拿不到当前用户信息：CartInterceptor 没有执行，检查 fkmallWebConfig 里的拦截器注册");
        }
        return userInfoTo;
    }

    /*
     * 获取购物车的Hash操作对象
     */
    private BoundHashOperations<String, Object, Object> getCartOps() {
        //得到当前用户信息
        UserInfoTo userInfoTo = getUserInfo();
        String id = userInfoTo.getUserId() != null
                ? userInfoTo.getUserId().toString()
                : userInfoTo.getUserKey();

        BoundHashOperations<String, Object, Object> operations = redisTemplate.boundHashOps(getCartKey(id));
        return operations;
    }

    /**
     * 把整个购物车 Hash 里的值都取出来并反序列化成购物项
     * Redis 里存的是 JSON 字符串（见 addToCart），所以这里统一 JSON.parseObject
     */
    private List<CartItemVo> getCartItems(String cartKey) {
        BoundHashOperations<String, Object, Object> cartOps = redisTemplate.boundHashOps(cartKey);
        List<Object> values = cartOps.values();
        List<CartItemVo> items = new ArrayList<>();
        if (!CollectionUtils.isEmpty(values)) {
            for (Object value : values) {
                items.add(JSON.parseObject(value.toString(), CartItemVo.class));
            }
        }
        return items;
    }


    @Override
    public void clearCart(String cartKey) {
        redisTemplate.delete(cartKey);
    }


    @Override
    public void checkItem(Long skuId, Integer check) {
        CartItemVo cartItem = getCartItem(skuId);
        // 商品已经不在购物车里了（并发删除 / 页面停留太久后重复点击），直接忽略，不要 NPE
        if (cartItem == null) {
            return;
        }
        cartItem.setCheck(check == 1 ? true : false);
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();
        cartOps.put(skuId.toString(), JSON.toJSONString(cartItem));
    }

    /**
     * 全选 / 取消全选
     *
     * 和 checkItem 的区别：这里一次改完整个购物车，所以直接拿 cartKey 操作 Hash，
     * 不再一个个 skuId 调（N 个商品就 N 次 Redis 往返，没必要）。
     */
    @Override
    public void checkAll(Integer check) {
        UserInfoTo userInfoTo = getUserInfo();
        String id = userInfoTo.getUserId() != null
                ? userInfoTo.getUserId().toString()
                : userInfoTo.getUserKey();
        String cartKey = getCartKey(id);

        List<CartItemVo> items = getCartItems(cartKey);
        if (CollectionUtils.isEmpty(items)) {
            return;
        }
        BoundHashOperations<String, Object, Object> cartOps = redisTemplate.boundHashOps(cartKey);
        boolean flag = check != null && check == 1;
        for (CartItemVo item : items) {
            item.setCheck(flag);
            cartOps.put(item.getSkuId().toString(), JSON.toJSONString(item));
        }
    }

    @Override
    public void changeItemCount(Long skuId, Integer num) {
        CartItemVo cartItem = getCartItem(skuId);
        // 同上：购物车里已经没有这个 sku 时直接忽略
        if (cartItem == null) {
            return;
        }
        cartItem.setCount(num);
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();
        cartOps.put(skuId.toString(), JSON.toJSONString(cartItem));
    }

    @Override
    public void deleteItem(Long skuId) {
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();
        cartOps.delete(skuId.toString());
    }

    @Override
    public List<CartItemVo> getCurrentUserCartItems() {
        UserInfoTo userInfoTo = getUserInfo();
        if (userInfoTo.getUserId() == null) {
            // 未登录：给空集合而不是 null，调用方（订单确认页）拿去遍历/求size都不会NPE
            return new ArrayList<>();
        }
        /*
         * 这里必须用 userId 取购物车！
         *
         * 登录用户的购物车 key 是 CART_PREFIX + userId，游客的是 CART_PREFIX + userKey。
         * 写成 userKey 的话，去读的是"未登录时那辆临时车"，而 getCart() 在登录时已经把
         * 临时车合并进登录车、并且 clearCart(tempCartKey) 删掉了 —— 于是这里永远读到空列表。
         * 现象：购物车页面有商品，点"去结算"进确认页，商品列表是空的，且没有任何报错。
         */
        String cartKey = getCartKey(userInfoTo.getUserId().toString());
        return getCartItems(cartKey).stream()
                // check 是 Boolean，直接用 item.getCheck() 自动拆箱，遇到 null 会 NPE
                .filter(item -> Boolean.TRUE.equals(item.getCheck()))
                .map(item -> {
                    // 远程查最新价格。可能失败、商品可能已下架、也可能没定价，所以每一步都要判空
                    R priceR = productFeignService.getPrice(item.getSkuId());
                    if (priceR != null && priceR.get("data") != null) {
                        item.setPrice(new BigDecimal(priceR.get("data").toString()));
                    }
                    return item;
                })
                .collect(Collectors.toList());
    }
}
