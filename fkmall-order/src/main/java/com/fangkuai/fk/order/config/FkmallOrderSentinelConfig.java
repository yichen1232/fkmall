package com.fangkuai.fk.order.config;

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
 * 订单服务 - Sentinel 自定义阻塞返回（限流/熔断时返回的 JSON）
 *
 * <p>原先这段是照旧版注释着的（注释里列的三条不兼容原因现在都解决了）：
 * <ol>
 *   <li>依赖：common 里统一引入了 spring-cloud-starter-alibaba-sentinel</li>
 *   <li>API：Boot 3 用 {@code sentinel-spring-webmvc-v6x-adapter} 的 BlockExceptionHandler</li>
 *   <li>包名：com.xunqi.* → com.fangkuai.*</li>
 * </ol>
 *
 * @author fk
 */
@Configuration
public class FkmallOrderSentinelConfig {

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
