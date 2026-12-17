package com.fangkuai.fk.order.Feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "fkmall-product")
public interface ProductFeignnService {

    @GetMapping("/product/spuinfo/skuId/{id}")
    R getSpuInfoBySkuId(@PathVariable("id") Long id);

    /**
     * 批量判断这些 SKU 是不是全部包邮
     *
     * <p>返回体里 allFreeShipping=true 表示整单包邮：运费由商家承担。
     * 调用方要在远程失败时按「不包邮」兜底，不能白送运费。
     */
    @GetMapping("/product/spuinfo/all-free-shipping")
    R allFreeShipping(@RequestParam("skuIds") List<Long> skuIds);
}
