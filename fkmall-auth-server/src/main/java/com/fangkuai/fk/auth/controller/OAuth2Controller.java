package com.fangkuai.fk.auth.controller;

import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.auth.component.SocialLoginComponent;
import com.fangkuai.fk.auth.feign.MemberFeignService;
import com.fangkuai.fk.auth.vo.SocialUser;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 社交登录（微信开放平台 / QQ 互联）
 *
 * 两个入口：
 *   GET /oauth2/{provider}/authorize   浏览器点第三方图标 → 302 到平台授权页（扫码）
 *   GET /oauth2/{provider}/callback    平台回调，带 code → 换用户信息 → 找/建会员 → 写 session → 回首页
 *
 * provider 取 wechat / qq。
 *
 * state 的作用是防 CSRF：发起授权时随机生成一个存进 Redis（10 分钟），
 * 回调时校验并删除，对不上就是伪造的回调。
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class OAuth2Controller {

    private static final String STATE_CACHE_PREFIX = "oauth:state:";

    private final SocialLoginComponent socialLoginComponent;
    private final MemberFeignService memberFeignService;
    private final StringRedisTemplate redisTemplate;

    @Value("${fkmall.auth.base-url}")
    private String authBaseUrl;

    @Value("${fkmall.mall.base-url}")
    private String mallBaseUrl;

    /**
     * 发起授权：生成 state → 存 Redis → 302 到平台授权页
     */
    @GetMapping("/oauth2/{provider}/authorize")
    public String authorize(@PathVariable("provider") String provider,
                            RedirectAttributes redirectAttributes) {

        // 没配 AppID/AppSecret（还是 yml 里的占位值）就直接告诉用户接口不可用，
        // 不要跳到微信/QQ 那边去拿一个"应用未上线 / redirect_uri 参数错误"的冷冰冰的错误页
        if (!socialLoginComponent.isConfigured(provider)) {
            log.warn("【社交登录】{} 未配置 appId/appSecret，接口暂不可用", provider);
            redirectAttributes.addFlashAttribute("errors", java.util.Map.of("msg", "该接口暂不可用"));
            return "redirect:" + authBaseUrl + "/login.html";
        }

        String state = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(STATE_CACHE_PREFIX + state, provider, 10, TimeUnit.MINUTES);

        String url = socialLoginComponent.buildAuthorizeUrl(provider, state);
        log.info("【社交登录】跳转授权页 provider={}, state={}", provider, state);
        return "redirect:" + url;
    }

    /**
     * 平台回调：校验 state → 用 code 换用户信息 → 调 member 找/建会员 → 写 session
     */
    @GetMapping("/oauth2/{provider}/callback")
    public String callback(@PathVariable("provider") String provider,
                           @RequestParam(value = "code", required = false) String code,
                           @RequestParam(value = "state", required = false) String state,
                           HttpSession session,
                           RedirectAttributes redirectAttributes) {

        String loginPage = "redirect:" + authBaseUrl + "/login.html";

        // 1、校验 state，防止伪造回调
        if (state == null) {
            return fail(redirectAttributes, loginPage, "state 缺失，请重新登录");
        }
        String cachedProvider = redisTemplate.opsForValue().get(STATE_CACHE_PREFIX + state);
        redisTemplate.delete(STATE_CACHE_PREFIX + state);
        if (cachedProvider == null || !cachedProvider.equals(provider)) {
            return fail(redirectAttributes, loginPage, "state 已失效，请重新登录");
        }

        // 2、用户点了取消授权时，平台回调里没有 code
        if (code == null) {
            return fail(redirectAttributes, loginPage, "您取消了授权");
        }

        try {
            // 3、code 换用户信息
            SocialUser socialUser = socialLoginComponent.loginByCode(provider, code);

            // 4、交给 member 服务：按 socialUid 找会员，没有就自动注册一个
            R result = memberFeignService.oauth2Login(socialUser);
            if (!Integer.valueOf(0).equals(result.getCode())) {
                Object msg = result.get("msg");
                return fail(redirectAttributes, loginPage, msg == null ? "社交登录失败" : msg.toString());
            }

            // 5、写 session（单点登录那节会把 session 换成 Redis 共享）
            //    同样必须转成 MemberResponseVo，不能直接放 result.get("member")（那是 LinkedHashMap）
            MemberResponseVo member = result.getData("member", new TypeReference<MemberResponseVo>() {
            });
            session.setAttribute(AuthServerConstant.LOGIN_USER, member);
            log.info("【社交登录】登录成功 provider={}, socialUid={}", provider, socialUser.getSocialUid());
            return "redirect:" + mallBaseUrl;

        } catch (Exception e) {
            log.error("【社交登录】回调处理失败 provider={}", provider, e);
            return fail(redirectAttributes, loginPage, "社交登录失败，请稍后重试");
        }
    }

    private String fail(RedirectAttributes redirectAttributes, String loginPage, String message) {
        redirectAttributes.addFlashAttribute("errors", java.util.Map.of("msg", message));
        return loginPage;
    }
}
