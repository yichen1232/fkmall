package com.fangkuai.fk.product.config;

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
 * 商品服务 - Sentinel 自定义阻塞返回（限流/熔断时返回的 JSON）
 *
 * <p>Boot 3 必须用 {@code com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.BlockExceptionHandler}
 * （v6x 适配 Spring 6 / jakarta.servlet）；旧版的
 * {@code com.alibaba.csp.sentinel.adapter.servlet.callback.UrlBlockHandler} 是 javax 老 API，引不到。
 *
 * @author fk
 */
@Configuration
public class FkmallProductSentinelConfig {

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
