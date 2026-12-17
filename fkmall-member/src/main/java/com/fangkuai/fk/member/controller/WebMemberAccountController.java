package com.fangkuai.fk.member.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.member.dao.MemberDao;
import com.fangkuai.fk.member.entity.MemberEntity;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.regex.Pattern;

/**
 * 注册前的账号查重（Vue 注册页用）
 *
 * 为什么要这个接口：
 *   真正「手机号不能重复」的关口在 MemberServiceImpl.regist() 里（checkPhoneUnique → PhoneException），
 *   但那要等用户填完验证码提交才报错，而获取验证码有 60 秒冷却 —— 白等一分钟才知道号码已被注册。
 *   所以注册页在「获取验证码」之前先调这个接口问一次，是重复号就直接提示「该手机号已注册，请直接登录」。
 *
 * 只读、不改任何业务逻辑：
 *   直接 count ums_member.mobile，和 ServiceImpl 里的 checkPhoneUnique 完全同一个判据。
 *   regist() 里的校验保留不动 —— 前端预检只是体验优化，后端兜底才是硬约束
 *   （并发下两个请求可能都过预检，最终仍由 regist() 的唯一性校验/数据库唯一索引拦住）。
 *
 * 路径挂在 /member/web/** 下：member 模块的 LoginUserInterceptor 对 /member/** 直接放行，
 * 所以没登录也能调（注册页本来就是未登录状态）。
 */
@RestController
@RequestMapping("/member/web/account")
@RequiredArgsConstructor
public class WebMemberAccountController {

    /** 手机号规则和 auth 服务保持一致：1 开头，第二位 3-9，共 11 位 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private final MemberDao memberDao;

    /**
     * 手机号是否还能用来注册
     *
     * 返回 { available: true } 可用；{ available: false } 已被注册。
     * 格式不对返回 400（和 auth 服务 /auth/web/register 的提示一致）。
     */
    @GetMapping("/check-phone")
    public R checkPhone(@RequestParam(value = "phone", required = false) String phone) {
        String mobile = StringUtils.trimToEmpty(phone);
        if (!PHONE_PATTERN.matcher(mobile).matches()) {
            return R.error(400, "手机号格式不正确");
        }

        Long count = memberDao.selectCount(new QueryWrapper<MemberEntity>().eq("mobile", mobile));
        boolean available = count == null || count == 0;
        return R.ok()
                .put("available", available)
                .put("phone", mobile);
    }
}
