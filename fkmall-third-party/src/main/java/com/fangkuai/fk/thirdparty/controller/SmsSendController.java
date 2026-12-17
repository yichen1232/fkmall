package com.fangkuai.fk.thirdparty.controller;

import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.thirdparty.component.SmsComponent;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 第三方服务 - 短信发送接口
 *
 * 调用链：认证服务 LoginController 生成验证码 → Feign 调本接口 → SmsComponent 调阿里云
 *
 * 走的是服务间调用（Nacos 服务发现 + Feign），不经过网关；
 * 网关里那条 /api/thirdparty/** 是给浏览器/后台用的，短信这条用不到。
 *
 * 返回值约定：成功 code=0，失败 code 非 0 且带 msg，
 * 因为 fkmall-common 的 R.ok() 是空的对象（不带 code 字段），所以成功时要显式 put("code", 0)，
 * 否则调用方读 r.get("code") 会是 null，判断起来很别扭。
 *
 * @author fk
 */
@RestController
@RequiredArgsConstructor
public class SmsSendController {

    private final SmsComponent smsComponent;

    @GetMapping("/sms/sendCode")
    public R sendCode(@RequestParam("phone") String phone,
                      @RequestParam("code") String code) {

        boolean success = smsComponent.sendCode(phone, code);
        if (!success) {
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(), "短信发送失败，请稍后重试");
        }
        return R.ok().put("code", 0);
    }
}
