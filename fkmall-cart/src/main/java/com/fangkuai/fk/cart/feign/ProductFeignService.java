package com.fangkuai.fk.cart.feign;


import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.math.BigDecimal;
import java.util.List;

/**
 * 远程调用商品服务
 *
 * 注意两点（否则不是启动报错就是 404）：
 *   1) @FeignClient 必须写服务名，Spring Cloud OpenFeign 的 FeignClientsRegistrar 拿不到
 *      name/value 会直接抛 IllegalStateException: Either 'name' or 'value' must be provided in @FeignClient；
 *   2) 路径要写商品服务 controller 上的完整路径（feign 是服务直连、不过网关，网关的 /api 前缀不适用）：
 *      SkuInfoController          -> @RequestMapping("product/skuinfo")          + /info/{skuId}
 *      SkuSaleAttrValueController -> @RequestMapping("product/skusaleattrvalue") + /stringlist/{skuId}
 */
@FeignClient("fkmall-product")
public interface ProductFeignService {

    @RequestMapping("/product/skuinfo/info/{skuId}")
    //@RequiresPermissions("product:skuinfo:info")
    R info(@PathVariable("skuId") Long skuId);

    @GetMapping("/product/skusaleattrvalue/stringlist/{skuId}")
    List<String> getSkusaleAttrValues(@PathVariable("skuId") Long skuId);

    @GetMapping("/product/skuinfo/{skuId}/price")
    R getPrice(@PathVariable("skuId") Long skuId);
}
