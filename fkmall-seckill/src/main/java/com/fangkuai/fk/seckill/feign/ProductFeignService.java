package com.fangkuai.fk.seckill.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 远程调商品服务
 * @author fk
 */
@FeignClient(name = "fkmall-product")
public interface ProductFeignService {

    @GetMapping("/product/skuinfo/info/{skuId}")
    R getskuinfo(@PathVariable("skuId") Long skuId);
}
