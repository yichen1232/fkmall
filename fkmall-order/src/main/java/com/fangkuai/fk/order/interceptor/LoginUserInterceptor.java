package com.fangkuai.fk.order.interceptor;


import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fangkuai.common.vo.MemberResponseVo;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static com.fangkuai.common.constant.AuthServerConstant.LOGIN_USER;

/**
 * @Description: 登录拦截器
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-07-02 18:37
 **/

@Slf4j
@Component
public class LoginUserInterceptor implements HandlerInterceptor {

    public static ThreadLocal<MemberResponseVo> loginUser = new ThreadLocal<>();

    /**
     * 后台（RuoYi 管理端）用的是 admin 的 JWT，不是商城会员的 session。
     * 管理端要查订单（订单管理、库存工单选订单等），如果也按会员 session 校验，
     * 后台请求会被 302 跳到 https://auth.fkmall.work/login.html，页面永远是空的。
     *
     * 所以这里加一条分流：请求同时满足
     *   1. 路径属于「后台管理端接口」（下面 ADMIN_API_PATHS）；
     *   2. 带的是有效的 RuoYi 管理员 token（Authorization: Bearer xxx，且 Redis 里有 login_tokens:<uuid>）；
     * 才放行，并且不设置 loginUser（后台请求没有会员身份，订单列表走 queryPage 的全量分支）。
     *
     * 为什么不是把 /order/order/list 直接加进 NOT_NEED_LOGIN_PATHS：
     *   那样等于任何人 curl 一下就能导出全站订单（订单号、收货人、手机号、金额），
     *   而这条接口原来只按登录拦，任何注册会员登录后也能查到别人的订单。
     *   用「有效管理员 token」做门槛，既让后台能用，又不会裸奔。
     *
     * 关于 token 的校验强度：
     *   RuoYi 的 JWT 里 login_user_key 是登录时生成的 uuid，真正的凭据状态存在 Redis
     *   （key = login_tokens:<uuid>，登录才有、退出/过期就没了）。
     *   这里只解析 payload 取 uuid，再问 Redis 存不存在——不校验签名也足够安全：
     *   签名只是防篡改 payload，而能放行的凭据是 Redis 里那条真实存在的登录态，
     *   伪造一个 uuid 在 Redis 里是查不到的。这样也就不用把 RuoYi 的 token.secret 搬过来。
     */
    private static final String[] ADMIN_API_PATHS = {
            "/order/order/admin/**",             // 本次新增的后台专用接口
            "/order/order/list",                 // 后台订单列表
            "/order/order/info/**",              // 后台订单详情
            "/order/order/delivery",             // 后台发货
            "/order/order/close",                // 后台关闭订单
            "/order/order/items/**",             // 后台订单明细（详情弹窗）
            "/order/order/trend",                // 后台统计页的订单数趋势
            "/order/order/dashboard",            // 首页看板（商家/管理员都走这里，靠 X-Merchant-Id 分视角）
            "/order/order/save",
            "/order/order/update",
            "/order/order/delete",
            "/order/orderitem/**",               // 订单明细（后台）
            "/order/orderoperatehistory/**",     // 订单操作历史（后台）
            "/order/orderreturnapply/**",        // 退货申请（后台）
            "/order/orderreturnreason/**",       // 退货原因（后台）
            "/order/ordersetting/**",            // 订单设置（后台）
            "/order/paymentinfo/**",             // 支付流水（后台）
            "/order/refundinfo/**",              // 退款信息（后台）
            "/order/mqmessage/**"                // 消息（后台）
    };

    /** RuoYi 端约定：JWT claim 里放 uuid，Redis key 前缀 login_tokens: */
    private static final String RUOYI_JWT_UUID_CLAIM = "login_user_key";
    private static final String RUOYI_REDIS_TOKEN_PREFIX = "login_tokens:";

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 不需要登录就能访问的路径（支付回调、订单状态查询接口）
     * 改成一圈常量集中管理，加白名单只加一行，不用再复制一个 AntPathMatcher
     *
     * 注意 "/error"：Spring Boot 处理异常时会内部转发一次 /error，
     * 如果 /error 也被拦，真正的 500 会变成 302 跳登录页 —— 报错信息全被吃掉，
     * 排查时只能看到"莫名跳到登录页"。这个坑踩过一次，必须放行。
     */
    private static final String[] NOT_NEED_LOGIN_PATHS = {
            "/order/order/status/**",   // 支付成功后前端轮询订单状态
            "/payed/notify",            // 支付宝异步通知
            "/pay/notify",              // 其它渠道（微信）异步通知
            "/error"                    // 放行 /error，否则 500 被伪装成 302
    };

    /** 未登录时跳转的登录页（域名集中在这里，换域名只改一行） */
    private static final String LOGIN_PAGE_URL = "https://auth.fkmall.work/login.html";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        /*
         * 错误页转发（DispatcherType.ERROR）直接放行。
         *
         * 业务代码抛异常后，Tomcat 会 include 一次 /error 去渲染错误页，
         * 这时候响应往往已经 committed 了。如果还在这里调 request.getSession()（=getSession(true)），
         * Tomcat 直接抛：
         *   IllegalStateException: Cannot create a session after the response has been committed
         * 结果真正的 500 原因被这第二个异常盖掉，排查时完全看不到。
         */
        if (DispatcherType.ERROR.equals(request.getDispatcherType())) {
            return true;
        }

        String uri = request.getRequestURI();
        AntPathMatcher antPathMatcher = new AntPathMatcher();
        for (String pattern : NOT_NEED_LOGIN_PATHS) {
            if (antPathMatcher.match(pattern, uri)) {
                return true;
            }
        }

        // 后台管理端：路径命中管理端接口 + 带有效 RuoYi 管理员 token，直接放行（不写 loginUser）
        if (isAdminApi(antPathMatcher, uri) && hasValidAdminToken(request)) {
            return true;
        }

        /*
         * 用 getSession(false)：只读、不创建。
         * 用无参的 getSession() 会「没有就新建」，在响应已提交/只读场景下会抛上面那个
         * IllegalStateException；而且这里只是"读登录用户"，本来就不该建会话。
         * （购物车的 CartInterceptor 也是同样的写法，注释里踩过这个坑。）
         */
        HttpSession session = request.getSession(false);
        MemberResponseVo attribute = session == null ? null
                : (MemberResponseVo) session.getAttribute(LOGIN_USER);

        if (attribute != null) {
            //把登录后用户的信息放在ThreadLocal里面进行保存
            loginUser.set(attribute);

            return true;
        } else {
            /*
             * 未登录：用 302 重定向，而不是 out.println 一段 <script>。
             *
             * 原来那种写法返回的是 HTTP 200，浏览器、网关日志、监控都看不出这是"未登录"，
             * 排查时容易误判成页面渲染问题；而且把跳转逻辑写死在 HTML 字符串里也不好维护。
             * 注意：改成 302 后浏览器直接跳登录页，不会再弹 alert 提示框。
             */
            redirectToLogin(request, response);
            return false;
        }
    }

    /**
     * 跳登录页。域名单独放这儿，以后换域名只改一处。
     * 用 sendRedirect 而不是拼 <script>，状态码是 302，网关日志和监控能直接看出是未登录。
     */
    private void redirectToLogin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(LOGIN_PAGE_URL);
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) throws Exception {

    }

    /** 路径是否属于后台管理端接口 */
    private boolean isAdminApi(AntPathMatcher matcher, String uri) {
        for (String pattern : ADMIN_API_PATHS) {
            if (matcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否带着有效的 RuoYi 管理员 token
     *
     * 只看两件事：Authorization 前缀是不是 Bearer；JWT payload 里的 login_user_key
     * 对应的 Redis key（login_tokens:<uuid>）是否还存在。存在 = 后台当前确实有人登录着。
     */
    private boolean hasValidAdminToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        String uuid = readUuidFromJwt(authorization.substring("Bearer ".length()));
        if (uuid == null || uuid.isEmpty()) {
            return false;
        }
        try {
            Boolean exists = stringRedisTemplate.hasKey(RUOYI_REDIS_TOKEN_PREFIX + uuid);
            if (Boolean.TRUE.equals(exists)) {
                log.debug("【后台放行】uri={}, ruoyiUuid={}", request.getRequestURI(), uuid);
                return true;
            }
            log.debug("【后台凭据无效】uri={}, redis 里没有 login_tokens:{}（token 已过期或已退出）",
                    request.getRequestURI(), uuid);
            return false;
        } catch (Exception e) {
            // Redis 挂了就退回会员校验，不因为鉴权组件异常把后台请求当成已登录放行
            log.warn("【后台凭据校验异常】按未登录处理，uri={}", request.getRequestURI(), e);
            return false;
        }
    }

    /** 从 JWT 的 payload 段取 login_user_key（这里不验签，放行凭据以 Redis 中的登录态为准） */
    private String readUuidFromJwt(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) {
                return null;
            }
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            JSONObject json = JSON.parseObject(payload);
            return json == null ? null : json.getString(RUOYI_JWT_UUID_CLAIM);
        } catch (Exception e) {
            log.debug("【后台凭据无效】JWT 解析失败", e);
            return null;
        }
    }

    /**
     * 必须清 ThreadLocal！
     *
     * Tomcat 的线程是复用的，preHandle 里 set 之后不清，上一个请求的登录用户会一直挂在
     * 这个线程上。特别是白名单路径（上面 NOT_NEED_LOGIN_PATHS）直接 return true、既不 set
     * 也不清，那些请求里读 loginUser.get() 拿到的会是别人的登录信息。
     * 和 RequestContextHolder 同一个道理，见 OrderServiceImpl.confirmOrder()。
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        loginUser.remove();
    }
}
