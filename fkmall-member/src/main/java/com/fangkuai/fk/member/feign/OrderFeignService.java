package com.fangkuai.fk.member.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient("fkmall-order")
public interface OrderFeignService {

    // 路径是 /order/order/listWithItem（OrderController 上的 @RequestMapping("order/order")）
    // 原来写成 /orde/order/...，少了个 r，feign 直接 404
    @GetMapping("/order/order/listWithItem")
    public R listWithItem(@RequestParam Map<String, Object> params);
}
