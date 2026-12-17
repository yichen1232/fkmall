package com.fangkuai.fk.auth.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 认证服务 → 第三方服务
 *
 * 短信是对外部供应商的依赖，统一由 fkmall-third-party 封装，
 * 认证服务只负责生成验证码和校验，具体怎么发（换服务商、加签名、限流重试）不影响这里。
 *
 * 走 Nacos 服务发现 + Feign，不经过网关，所以路径直接写第三方的原始路径 /sms/sendCode，
 * 不要带 /api/thirdparty 前缀（那是浏览器访问时才用的网关路径）。
 *
 * @author fk
 */
@FeignClient("fkmall-third-party")
public interface ThirdPartFeignService {

    @GetMapping("/sms/sendCode")
    R sendCode(@RequestParam("phone") String phone, @RequestParam("code") String code);
}
