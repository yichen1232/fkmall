package com.fangkuai.fk.seckill.config;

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
 * 秒杀服务 - Sentinel 自定义阻塞返回
 *
 * <p>写法照购物车的 fkmallCartSentinelConfig：Boot 3 必须用
 * {@code com.alibaba.csp.sentinel.adapter.spring.webmvc_v6x.callback.BlockExceptionHandler}
 * （v6x 就是适配 Spring 6 / jakarta.servlet 的那一版）。
 * 旧版的 {@code com.alibaba.csp.sentinel.adapter.servlet.callback.UrlBlockHandler}
 * 是 Sentinel 1.x 的 javax 版本，本项目依赖里没有那个包，直接抄会编译不过。
 *
 * @author fk
 */
@Configuration
public class FkmallSeckillSentinelConfig {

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
