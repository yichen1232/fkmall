package com.fangkuai.fk.member.config;

import com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.BlockExceptionHandler;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.fastjson.JSON;
import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.common.utils.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * 会员服务 - Sentinel 自定义阻塞返回（限流/熔断时返回的 JSON）
 *
 * <p>原先这段是注释状态（旧写法用 javax 的 UrlBlockHandler，Boot 3 引不到）。
 * 现在按 Boot 3 的写法改成 {@code BlockExceptionHandler} Bean，和购物车/秒杀一致。
 *
 * @author fk
 */
@Configuration
public class FkmallMemberSentinelConfig {

    @Bean
    public BlockExceptionHandler blockExceptionHandler() {
        return new BlockExceptionHandler() {
            @Override
            public void handle(HttpServletRequest request, HttpServletResponse response,
                               String resourceName, BlockException ex) throws IOException {
                R error = R.error(BizCodeEnume.TO_MANY_REQUEST.getCode(), BizCodeEnume.TO_MANY_REQUEST.getMessage());
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json");
                response.getWriter().write(JSON.toJSONString(error));
            }
        };
    }

}
