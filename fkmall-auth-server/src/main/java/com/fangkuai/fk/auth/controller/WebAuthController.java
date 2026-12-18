package com.fangkuai.fk.auth.controller;

import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.auth.feign.MemberFeignService;
import com.fangkuai.fk.auth.vo.UserLoginVo;
import com.fangkuai.fk.auth.vo.UserRegisterVo;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 登录 / 注册的 JSON 接口（Vue 版用）
 *
 * 为什么单独写：
 *   老的 LoginController 是 @Controller + 表单绑定 + RedirectAttributes + "redirect:https://fkmall.work"，
 *   那是给 Thymeleaf 页面用的，浏览器会整页跳转，Vue 侧拿不到结构化的成败信息。
 *   这里把同一套逻辑（member 服务登录、写 session、Redis 验证码）以 JSON 形式再暴露一份，
 *   老的 login.html / reg.html 一行不改，继续可用。
 *
 * 踩过的坑（和老 LoginController 保持一致，别改）：
 *   1) R.getCode() 是 (Integer) get("code")，可能为 null，必须用 Integer.valueOf(0).equals(...) 比，
 *      写成 == 0 会在 member 返回 R.ok()（无 code）时 NPE；
 *   2) session 里存的必须是 MemberResponseVo，不能是 Feign 反序列化出来的 LinkedHashMap，
 *      否则 cart 等其他服务取出来强转会 ClassCastException。
 *
 * Dev 环境说明：
 *   Cookie 名 FKMSESSION、Domain=fkmall.work（见 fkmallSessionConfig）。
 *   Vite 代理里配了 cookieDomainRewrite，开发时把 Domain 改写成 localhost，
 *   这样浏览器才肯在 localhost:5173 存这个 Cookie —— 不需要改 hosts。
 */
@RestController
@RequestMapping("/auth/web")
@RequiredArgsConstructor
public class WebAuthController {

    /** 手机号规则和老控制器一致：1 开头，第二位 3-9，共 11 位 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    /** 验证码 60 秒内不许重发 */
    private static final long SMS_RESEND_MILLIS = 60_000L;

    /** 验证码有效期 10 分钟 */
    private static final long SMS_CODE_TTL_MINUTES = 10L;

    private final MemberFeignService memberFeignService;
    private final StringRedisTemplate redisTemplate;

    // ============================ 登录 ============================

    @PostMapping("/login")
    public R login(@RequestBody UserLoginVo vo, HttpSession session) {
        if (vo == null || StringUtils.isBlank(vo.getLoginacct()) || StringUtils.isBlank(vo.getPassword())) {
            return R.error(400, "账号和密码都要填写");
        }

        R loginResult;
        try {
            loginResult = memberFeignService.login(vo);
        } catch (Exception e) {
            return R.error(503, "会员服务不可用，请确认 fkmall-member 已启动（端口 8000）");
        }

        if (Integer.valueOf(0).equals(loginResult.getCode())) {
            MemberResponseVo member = loginResult.getData("member", new TypeReference<MemberResponseVo>() {
            });
            if (member == null) {
                return R.error("登录返回数据异常：缺少 member 字段");
            }
            // 关键：写进 Redis session（@EnableRedisHttpSession），其他微服务才读得到登录态
            session.setAttribute(AuthServerConstant.LOGIN_USER, member);
            return R.ok().put("member", member);
        }

        Object msg = loginResult.getData("msg", new TypeReference<String>() {
        });
        return R.error(msg == null ? "账号或密码错误" : msg.toString());
    }

    // ============================ 注册 ============================

    @PostMapping("/register")
    public R register(@RequestBody UserRegisterVo vo) {
        if (vo == null) {
            return R.error(400, "参数不能为空");
        }

        // 1. 参数校验：和老控制器的 @Valid 注解规则保持一致，只是改成手写，方便返回 JSON
        String userName = StringUtils.trimToEmpty(vo.getUserName());
        String password = StringUtils.trimToEmpty(vo.getPassword());
        String phone = StringUtils.trimToEmpty(vo.getPhone());
        String code = StringUtils.trimToEmpty(vo.getCode());

        if (userName.length() < 3 || userName.length() > 19) {
            return R.error(400, "用户名长度在 3-19 字符");
        }
        if (password.length() < 6 || password.length() > 18) {
            return R.error(400, "密码必须是 6-18 位字符");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            return R.error(400, "手机号格式不正确");
        }
        if (code.isEmpty()) {
            return R.error(400, "验证码不能为空");
        }

        // 2. 校验 Redis 里的验证码（格式：code_发送时间戳）
        String redisKey = AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone;
        String cached = redisTemplate.opsForValue().get(redisKey);
        boolean matched = StringUtils.isNotEmpty(cached)
                && cached.contains("_")
                && code.equals(cached.split("_")[0]);
        if (!matched) {
            return R.error(400, "验证码错误");
        }

        // 3. 调会员服务注册
        R regResult;
        try {
            regResult = memberFeignService.regist(vo);
        } catch (Exception e) {
            return R.error(503, "会员服务不可用，请确认 fkmall-member 已启动（端口 8000）");
        }
        if (!Integer.valueOf(0).equals(regResult.getCode())) {
            Object data = regResult.getData(new TypeReference<String>() {
            });
            Object msg = data != null ? data : regResult.get("msg");
            return R.error(msg == null ? "注册失败，请稍后重试" : msg.toString());
        }

        // 4. 成功后才删验证码：失败时留着，用户改个用户名就能重试，不用再等 60 秒
        redisTemplate.delete(redisKey);
        return R.ok();
    }

    // ============================ 验证码 ============================

    /**
     * 开发期 mock：直接把验证码返回给前端（真实短信通道没报备）
     * 上线前要换成「存 Redis + 交给 third-party 发送，返回值里绝不能带验证码」。
     */
    @GetMapping("/sms/sendCode")
    public R sendCode(@RequestParam("phone") String phone) {
        if (!PHONE_PATTERN.matcher(StringUtils.trimToEmpty(phone)).matches()) {
            return R.error(400, "手机号格式不正确");
        }

        String redisKey = AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone;
        String cached = redisTemplate.opsForValue().get(redisKey);
        if (cached != null && cached.contains("_")) {
            long lastSendTime = Long.parseLong(cached.split("_")[1]);
            long wait = SMS_RESEND_MILLIS - (System.currentTimeMillis() - lastSendTime);
            if (wait > 0) {
                return R.error(429, "请 " + (wait / 1000 + 1) + " 秒后再获取");
            }
        }

        String code = String.valueOf((int) ((Math.random() * 9 + 1) * 100000));
        redisTemplate.opsForValue().set(
                redisKey,
                code + "_" + System.currentTimeMillis(),
                SMS_CODE_TTL_MINUTES,
                TimeUnit.MINUTES);

        return R.ok().put("data", code);
    }

    // ============================ 登录态 / 退出 ============================

    /** 前端启动时调一次，用于顶栏显示"Hi，昵称"；未登录返回 member=null */
    @GetMapping("/me")
    public R me(HttpSession session) {
        Object user = session.getAttribute(AuthServerConstant.LOGIN_USER);
        return R.ok().put("member", user);
    }

    @PostMapping("/logout")
    public R logout(HttpSession session) {
        session.removeAttribute(AuthServerConstant.LOGIN_USER);
        try {
            session.invalidate();
        } catch (IllegalStateException ignored) {
            // session 早就过期了，重复退出不该报 500
        }
        return R.ok();
    }
}
