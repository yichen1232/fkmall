package com.fangkuai.fk.order.Feign;

import com.fangkuai.fk.order.vo.MemberAddressVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * 远程调用会员服务，查收货地址
 *
 * 三处都必须对，错任何一处表现都是「地址列表空」或 404：
 *   1) 服务名：nacos 里会员注册的是 fkmall-member（不是 fk-member）；
 *   2) 路径：会员 controller 类上是 @RequestMapping("member/memberreceiveaddress")，
 *      方法上是 /{menberId}，所以要拼成 /member/memberreceiveaddress/{menberId}；
 *   3) 参数：必须标 @PathVariable，否则 Feign 会把这个参数当成请求体发出去，
 *      路径里的 {menberId} 原样发过去 → 404。
 *
 * 注：menberId 这个拼写沿用现有代码，为了和会员服务的路径变量名对上，不做修改。
 */
@FeignClient("fkmall-member")
public interface MemberFeignService {


    @GetMapping("/member/memberreceiveaddress/{menberId}")
    List<MemberAddressVo> getAddress(@PathVariable("menberId") Long menberId);
}
