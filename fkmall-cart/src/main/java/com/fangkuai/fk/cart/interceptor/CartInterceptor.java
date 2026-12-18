package com.fangkuai.fk.cart.interceptor;

import com.alibaba.fastjson.JSON;
import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.constant.CartConstant;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.cart.to.UserInfoTo;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.UUID;

/**
 * 购物车拦截器：把「这次请求是谁（登录用户 / 临时游客）」放进 ThreadLocal，
 * 后面 CartController / CartService 直接取 {@link #threadLocal}，不用一层层传参。
 *
 * 两种身份：
 *   1) 登录用户：session 里有 auth 服务写下的 LOGIN_USER，用 userId 当购物车 key；
 *   2) 临时用户：没登录，浏览器里带一个 user-key（Cookie），用它当购物车 key。
 *      第一次来还没有这个 Cookie，就现场生成一个 UUID 并回写 Cookie，
 *      这样游客加的东西下次来还在（离线购物车）。
 */
@Component
public class CartInterceptor implements HandlerInterceptor {

    public static ThreadLocal<UserInfoTo> threadLocal = new ThreadLocal<>();

    /**
     * 游客购物车 Cookie 的域。
     *
     * 线上访问域名是 fkmall.work，这里必须写 fkmall.work：
     * 如果 Cookie 的 Domain 写成别的域名（之前写死的是旧的 .com 域名），
     * 浏览器收到 fkmall.work 响应里的 Set-Cookie 会直接丢弃，
     * 于是每次请求都会被当成新游客 —— 现象就是「加入购物车成功，但购物车永远是空的」。
     * 写成 fkmall.work 后，fkmall.work 及其子域（item/cart/...）都能带上同一个 Cookie。
     */
    private static final String COOKIE_DOMAIN = "fkmall.work";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        UserInfoTo userInfoTo = new UserInfoTo();
        // 注意用 getSession(false)：只是"读"登录用户，不是"建"会话。
        // 用 getSession() 的话，一旦这次请求没读到 auth 写的那个 FKMSESSION（旧 cookie / 重复 cookie /
        // session 已过期），购物车就会新建一个空 session 并把新的 FKMSESSION 写回浏览器，
        // 等于把登录态顶掉 —— 现象就是"刚登录完进购物车还是游客，再登录一次才正常"。
        // 游客购物车是按 user-key（Cookie）存的，本来也不需要 session。
        HttpSession session = request.getSession(false);
        Object attribute = session == null ? null : session.getAttribute(AuthServerConstant.LOGIN_USER);
        MemberResponseVo member = toMemberResponseVo(attribute);
        if (member != null) {
            userInfoTo.setUserId(member.getId());
        }

        boolean hasUserKey = false;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                // 比的是 Cookie 的「名字」常量（user-key），不是超时时间那个 int 常量。
                // 原来写 TEMP_USER_COOKIE_TIMEOUT，String.equals(int) 恒为 false，
                // 结果是游客每次都被当成新用户，购物车永远是空的。
                // 空值的 Cookie 也视为没有，重新发一个有效的。
                if (CartConstant.TEMP_USER_COOKIE_NAME.equals(cookie.getName())
                        && StringUtils.hasText(cookie.getValue())) {
                    userInfoTo.setUserKey(cookie.getValue());
                    userInfoTo.setTempUser(true);
                    hasUserKey = true;
                }
            }
        }

        // 浏览器里还没有有效的 user-key：先生成一个，并立刻回写 Cookie
        if (!hasUserKey) {
            userInfoTo.setUserKey(UUID.randomUUID().toString());
            userInfoTo.setTempUser(false);
            writeTempUserCookie(response, userInfoTo.getUserKey());
        }

        threadLocal.set(userInfoTo);
        return true;
    }

    /**
     * 把新生成的 user-key 回写到浏览器
     *
     * 直接放在 preHandle 里写（原来的 postHandle 要等 @ResponseBody 写完之后才执行，
     * 响应一旦提交再加 Set-Cookie 就可能丢），保证加购 / 查车两次请求拿到的是同一个 user-key。
     * 必须显式 Path=/：网关把 /api/cart/web/add 改写成 /cart/web/add 后，
     * 不写 Path 时容器会按后端路径给出默认 Path=/cart/web，
     * 浏览器后续请求 /api/cart/web/list 就不会带上这个 Cookie（又变成新游客）。
     */
    private void writeTempUserCookie(HttpServletResponse response, String userKey) {
        Cookie cookie = new Cookie(CartConstant.TEMP_USER_COOKIE_NAME, userKey);
        cookie.setPath("/");
        cookie.setDomain(COOKIE_DOMAIN);
        cookie.setMaxAge(CartConstant.TEMP_USER_COOKIE_TIMEOUT);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }

    /**
     * 把 session 里的 loginUser 转成 MemberResponseVo
     *
     * 为什么不能直接强转：session 存在 Redis 里是 JSON，登录用户有可能被存成了 Map
     * （auth 之前写的是 R.get("member")，R 由 Feign+Jackson 反序列化出来，里面的 member 就是 LinkedHashMap）。
     * 直接强转会抛：
     *   ClassCastException: class java.util.LinkedHashMap cannot be cast to class MemberResponseVo
     * 所以这里兼容两种形态：已经是对象就直接用，是 Map 就用 fastjson 转一次。
     */
    private MemberResponseVo toMemberResponseVo(Object attribute) {
        if (attribute instanceof MemberResponseVo) {
            return (MemberResponseVo) attribute;
        }
        if (attribute instanceof Map) {
            return JSON.parseObject(JSON.toJSONString(attribute), MemberResponseVo.class);
        }
        return null;
    }

    /**
     * 请求结束必须清掉：Tomcat 线程是复用的，不清会把上一个请求的用户串到下一个（ThreadLocal 泄漏）
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) throws Exception {
        threadLocal.remove();
    }
}
