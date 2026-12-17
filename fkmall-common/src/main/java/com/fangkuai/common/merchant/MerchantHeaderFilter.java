package com.fangkuai.common.merchant;

import java.io.IOException;

import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 从请求头读取商户 id 并写入 {@link MerchantContext}（请求结束后必然清理，避免线程池串号）。
 *
 * <p>请求头由网关（fkmall-gateway 的 MerchantContextGatewayFilter）根据后台登录态注入：
 * 商户账号 → {@code X-Merchant-Id: 123}；平台管理员 → 不注入。</p>
 *
 * @author fk
 */
public class MerchantHeaderFilter extends OncePerRequestFilter {

    /** 与网关约定的请求头名 */
    public static final String HEADER = "X-Merchant-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String raw = request.getHeader(HEADER);
        try {
            if (StringUtils.hasText(raw)) {
                try {
                    MerchantContext.set(Long.valueOf(raw.trim()));
                } catch (NumberFormatException ignore) {
                    // 头内容非法时按"平台视角"处理，不影响请求本身
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            MerchantContext.clear();
        }
    }
}
