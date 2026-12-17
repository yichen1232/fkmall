package com.fangkuai.fk.auth.controller;

import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.auth.feign.MemberFeignService;
import com.fangkuai.fk.auth.feign.ThirdPartFeignService;
import com.fangkuai.fk.auth.vo.UserLoginVo;
import com.fangkuai.fk.auth.vo.UserRegisterVo;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Controller
@RequiredArgsConstructor
public class LoginController {

    /** 宽松的手机号规则：1 开头，第二位 3-9，共 11 位 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private final ThirdPartFeignService thirdPartFeignService;
    private final MemberFeignService memberFeignService;

    private final StringRedisTemplate redisTemplate;

    /** 认证服务对外域名，配在 application.yml 的 fkmall.auth.base-url */
    @Value("${fkmall.auth.base-url}")
    private String authBaseUrl;

    /** 商城首页域名，登录成功后跳这里，配在 application.yml 的 fkmall.mall.base-url */
    @Value("${fkmall.mall.base-url}")
    private String mallBaseUrl;

    /** 失败回注册页：跳绝对地址，避免从 IP:20000 直连进来时被弹回 IP（静态资源在 nginx 上） */
    private String toRegPage() {
        return "redirect:" + authBaseUrl + "/reg.html";
    }

    /** 注册成功回登录页 */
    private String toLoginPage() {
        return "redirect:" + authBaseUrl + "/login.html";
    }

    /* ===== 真实发送短信的接口，先注释掉，改用下面的 sendCodeMock（虚拟验证码）=====
       短信通道还没报备、调试模板下发不稳定，收不到短信，所以暂时关掉这个接口。
       要恢复：把这段开头和结尾的注释符去掉，再把 reg.html 里 $.get 的地址换回 "/sms/sendCode"。

    @ResponseBody
    @GetMapping("/sms/sendCode")
    public R sendCode(@RequestParam("phone") String phone) {

        // 1、后端也校验一次手机号，不能只靠前端
        if (phone == null || !PHONE_PATTERN.matcher(phone).matches()) {
            return R.error(BizCodeEnume.VAILD_EXCEPTION.getCode(), BizCodeEnume.VAILD_EXCEPTION.getMessage());
        }

        // 2、60 秒防重发：Redis 里存的是「验证码_发送时间戳」
        String redisKey = AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone;
        String cached = redisTemplate.opsForValue().get(redisKey);
        if (cached != null && cached.contains("_")) {
            long lastSendTime = Long.parseLong(cached.split("_")[1]);
            if (System.currentTimeMillis() - lastSendTime < 60_000L) {
                return R.error(BizCodeEnume.SMS_CODE_EXCEPTION.getCode(), BizCodeEnume.SMS_CODE_EXCEPTION.getMessage());
            }
        }

        // 3、生成 6 位验证码（100000 ~ 999999）
        String code = String.valueOf((int) ((Math.random() * 9 + 1) * 100000));

        // 4、先存 Redis 再发短信，顺序不能反：
        //    短信发出去后用户拿到的码必须能查到；先发后存万一存失败，用户会收到一个永远校验不过的码
        redisTemplate.opsForValue().set(redisKey, code + "_" + System.currentTimeMillis(), 10, TimeUnit.MINUTES);

        // 5、交给第三方服务去发
        R result = thirdPartFeignService.sendCode(phone, code);
        Object resultCode = result.get("code");
        if (resultCode != null && !Integer.valueOf(0).equals(resultCode)) {
            Object msg = result.get("msg");
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(),
                    msg == null ? "短信发送失败，请稍后重试" : msg.toString());
        }

        // 验证码只留在 Redis 和日志里，不再回给前端
        return R.ok();
    }

    ===== 真实接口结束 ===== */


    @ResponseBody
    @GetMapping("/sms/sendCode")
    public R sendCodeMock(@RequestParam("phone") String phone) {

        if (phone == null || !PHONE_PATTERN.matcher(phone).matches()) {
            return R.error(BizCodeEnume.VAILD_EXCEPTION.getCode(), BizCodeEnume.VAILD_EXCEPTION.getMessage());
        }

        /*
         * 【60 秒防重发】这一条无论短信通道开没开都必须有：
         * 没有它的话，这个接口可以被脚本无限刷（写 Redis、发短信都是成本，
         * 而且验证码 10 分钟有效、没有次数上限，等于给了暴力枚举的口子）。
         * Redis 里存的是 "验证码_发送时间戳"，所以第二个下划线后面就是上次发送时间。
         */
        String redisKey = AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone;
        String cached = redisTemplate.opsForValue().get(redisKey);
        if (cached != null && cached.contains("_")) {
            long lastSendTime = Long.parseLong(cached.split("_")[1]);
            if (System.currentTimeMillis() - lastSendTime < 60_000L) {
                return R.error(BizCodeEnume.SMS_CODE_EXCEPTION.getCode(), BizCodeEnume.SMS_CODE_EXCEPTION.getMessage());
            }
        }

        String code = String.valueOf((int) ((Math.random() * 9 + 1) * 100000));
        redisTemplate.opsForValue().set(redisKey, code + "_" + System.currentTimeMillis(), 10, TimeUnit.MINUTES);

        /*
         * 【注意：这是开发期的 mock】真实短信通道还没报备，所以这里直接把验证码回给前端，
         * reg.html 会用 alert 弹出来，方便注册流程能走通。
         * 上线前必须换回上面注释掉的 sendCode()：把 code 放 Redis 后交给 third-party 去发，
         * 返回值里【不能】带验证码，否则等于验证码白送。
         */
        // code=0 是给前端判断成功用的（前端写的是 data.code != 0），data 里才是验证码
        return R.ok().put("code", 0).put("data", code);
    }

    /**
     * 退出登录
     *
     * <p>路径保留 {@code /loguot.html}（历史拼写，前端链接也这么写），
     * 同时兼容正确拼写的 {@code /logout.html}，避免前端改链接时对不上。
     *
     * <p>三步都要做：
     * 1) 从 session 里摘掉登录用户（别的服务读 session 时立刻看不到登录态）；
     * 2) invalidate() 让 Spring Session 把 Redis 里那条 session 删掉
     *    （只 removeAttribute 的话 session 对象还在，用户再访问还是"已登录"的壳）；
     * 3) 回到登录页。
     * 不写这个接口的话用户根本没法注销 —— 登录态只能等 Redis 里的 session 过期。
     */
    @GetMapping({"/loguot.html", "/logout.html"})
    public String logout(HttpSession session) {
        session.removeAttribute(AuthServerConstant.LOGIN_USER);
        try {
            session.invalidate();
        } catch (IllegalStateException ignored) {
            // session 已经失效过，忽略即可（重复点"退出"不应报 500）
        }
        return toLoginPage();
    }

    /**
     * 注册
     *
     */
    @PostMapping("/register")
    public String regist(@Valid UserRegisterVo vo, BindingResult result,
                         RedirectAttributes redirectAttributes) {

        // 1、参数校验失败：字段名 → 错误提示，回填到注册页对应输入框下面
        if (result.hasErrors()) {
            // 同一个字段可能触发多条校验（用户名同时有 @NotEmpty 和 @Length），
            // 空值时优先报"不能为空/必须填写"，否则用户什么都没填却被告知"长度在6-18字符"，很莫名其妙
            Map<String, String> errors = new LinkedHashMap<>();
            for (FieldError fieldError : result.getFieldErrors()) {
                String field = fieldError.getField();
                String message = fieldError.getDefaultMessage();
                if (message == null) {
                    continue;
                }
                boolean blankTip = message.contains("不能为空") || message.contains("必须填写");
                if (blankTip || !errors.containsKey(field)) {
                    errors.put(field, message);
                }
            }
            // 把用户填过的内容也带回去，避免失败后整个表单被清空、让人从头再填一遍
            redirectAttributes.addFlashAttribute("vo", vo);
            redirectAttributes.addFlashAttribute("errors", errors);
            return toRegPage();
        }

        // 2、校验短信验证码
        String phone = vo.getPhone();
        String redisKey = AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone;
        String cached = redisTemplate.opsForValue().get(redisKey);

        boolean codeMatched = StringUtils.isNotEmpty(cached)
                && cached.contains("_")
                && vo.getCode() != null
                && vo.getCode().equals(cached.split("_")[0]);

        if (!codeMatched) {
            Map<String, String> errors = new HashMap<>();
            errors.put("code", "验证码错误");
            // 把用户填过的内容也带回去，避免失败后整个表单被清空、让人从头再填一遍
            redirectAttributes.addFlashAttribute("vo", vo);
            redirectAttributes.addFlashAttribute("errors", errors);
            return toRegPage();
        }

        // 3、验证码通过，真正注册（调 member 服务）
        R r = memberFeignService.regist(vo);

        // R.getCode() 返回的是 (Integer) get("code")，member 若返回 R.ok()（没有 code 键）会是 null，
        // 直接 r.getCode() == 0 会拆箱 NPE，所以用 equals 比
        if (!Integer.valueOf(0).equals(r.getCode())) {
            Object data = r.getData(new TypeReference<String>() {
            });
            Object msg = data != null ? data : r.get("msg");
            Map<String, String> errors = new HashMap<>();
            errors.put("msg", msg == null ? "注册失败，请稍后重试" : msg.toString());
            // 把用户填过的内容也带回去，避免失败后整个表单被清空、让人从头再填一遍
            redirectAttributes.addFlashAttribute("vo", vo);
            redirectAttributes.addFlashAttribute("errors", errors);
            return toRegPage();
        }

        // 4、注册成功才删验证码：
        //    失败时留着，用户可以改了用户名再提交，不用重新发一条短信
        redisTemplate.delete(redisKey);

        return toLoginPage();
    }


    @PostMapping("/login")
    public String login(UserLoginVo vo, RedirectAttributes attributes, HttpSession session) {

        R loginResult = memberFeignService.login(vo);

        // R.getCode() 是 (Integer) get("code")，member 若返回不带 code 的对象会是 null，
        // 直接 == 0 会拆箱 NPE，所以用 equals 比
        if (Integer.valueOf(0).equals(loginResult.getCode())) {
            // 登录成功：写 session（模板里用 session.loginUser 判断是否已登录）
            // 注意必须转成 MemberResponseVo 再放进去：
            //   R 是 Feign 用 Jackson 反序列化出来的 HashMap，get("member") 拿到的是 LinkedHashMap，
            //   直接存进 session，其他服务（cart 等）取出来强转 MemberResponseVo 会
            //   ClassCastException: LinkedHashMap cannot be cast to MemberResponseVo
            MemberResponseVo member = loginResult.getData("member", new TypeReference<MemberResponseVo>() {
            });
            session.setAttribute(AuthServerConstant.LOGIN_USER, member);
            return "redirect:" + mallBaseUrl;
        }

        // 失败：优先用 member 返回的 msg，拿不到就给个兜底文案
        Object msg = loginResult.getData("msg", new TypeReference<String>() {
        });
        Map<String, String> errors = new HashMap<>();
        errors.put("msg", msg == null ? "账号或密码错误" : msg.toString());
        attributes.addFlashAttribute("errors", errors);
        return toLoginPage();
    }
}
