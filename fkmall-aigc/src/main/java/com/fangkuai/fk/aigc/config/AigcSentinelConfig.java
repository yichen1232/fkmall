package com.fangkuai.fk.aigc.config;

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
 * AIGC 服务 - Sentinel 自定义阻塞返回（限流/熔断时返回的 JSON）
 *
 * <p>AI 接口单次调用成本高、耗时长，后续在 Sentinel 控制台按 /aigc/** 配置限流规则，
 * 被限流后统一返回 code=10002，前端按这个 code 提示「请求太频繁」。
 *
 * @author fk
 */
@Configuration
public class AigcSentinelConfig {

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
