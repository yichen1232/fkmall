package com.fangkuai.fk.member.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.RequestMapping;

@FeignClient("fkmall-coupon")
public interface CouponFeignService {


}
