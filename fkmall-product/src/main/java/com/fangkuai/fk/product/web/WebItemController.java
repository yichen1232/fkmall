package com.fangkuai.fk.product.web;

import com.fangkuai.fk.product.service.SkuInfoService;
import com.fangkuai.fk.product.vo.SkuItemVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.ExecutionException;

/**
 * 商品详情页的 JSON 接口（Vue 版用）
 *
 * 为什么单独写一个而不是改 itemController：
 *   - itemController 是 @Controller，返回 "item" 交给 Thymeleaf 渲染，
 *     老页面还要留着对照/回滚，不能动它；
 *   - 这里只是把同一个 skuInfoService.item(skuId) 的结果原样序列化成 JSON，
 *     不碰 service / dao / entity，业务逻辑零改动。
 *
 * 路径走 /product/web/**：
 *   开发：Vite 把 /api/product/** 代理到 10000 并剥掉 /api  -> /product/web/item/{skuId}
 *   线上：nginx -> 网关，网关路由 /api/product/** 同样剥掉 /api -> 同一个路径
 * 两边最终路径一致，前端代码不用改。
 */
@RestController
@RequestMapping("/product/web/item")
@RequiredArgsConstructor
public class WebItemController {

    private final SkuInfoService skuInfoService;

    @GetMapping("/{skuId}")
    public SkuItemVo item(@PathVariable("skuId") Long skuId) throws ExecutionException, InterruptedException {
        return skuInfoService.item(skuId);
    }
}
