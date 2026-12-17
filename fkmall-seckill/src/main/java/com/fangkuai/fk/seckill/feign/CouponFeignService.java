package com.fangkuai.fk.seckill.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 远程调优惠券服务（骨架，先建空方法）
 *
 * <p>秒杀场次和关联商品存在优惠券库 fk_sms 里，秒杀服务不建表，
 * 定时预热时通过它拿「最近 3 天上架的秒杀场次」。
 *
 * <p>补方法时按职责补：
 * {@code @PostMapping("/coupon/seceillsession/lates3DaySession")}
 * 返回 {@code R}，data 里是 {@code List<SeckillSessionWithSkusVo>}。
 * 注意：优惠券服务那边也得先把这个查询接口写出来。
 *
 * @author fk
 */
@FeignClient(name = "fkmall-coupon")
public interface CouponFeignService {

    @GetMapping("/coupon/seckillsession/late3DaySesson")
    R late3DaySesson();
}
