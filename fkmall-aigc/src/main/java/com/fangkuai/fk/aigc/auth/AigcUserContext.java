package com.fangkuai.fk.aigc.auth;

import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.vo.MemberResponseVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.util.StringUtils;

/**
 * AIGC - 读取商城 C 端登录态
 *
 * <p>登录态由 auth 服务写入 Redis 的 Spring Session，Cookie 名 FKMSESSION。
 * 这里用 getSession(false) 只读，不会给游客创建 session。
 * 注意：SSE 流是在异步线程中执行的，所以只在 Controller 线程里取成员并传 memberId 进去，
 * 不要在 Service/工具里再读 HttpServletRequest。
 *
 * @author fk
 */
public final class AigcUserContext {

    private AigcUserContext() {
    }

    public static MemberResponseVo currentMember(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(AuthServerConstant.LOGIN_USER);
        return value instanceof MemberResponseVo member ? member : null;
    }

    public static Long currentMemberId(HttpServletRequest request) {
        MemberResponseVo member = currentMember(request);
        return member == null ? null : member.getId();
    }

    /**
     * 获取客户端 IP（网关/Nginx 会带 X-Forwarded-For），游客按 IP 做配额
     */
    public static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

}
