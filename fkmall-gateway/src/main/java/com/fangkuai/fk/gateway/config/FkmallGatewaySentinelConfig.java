package com.fangkuai.fk.gateway.config;

import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.GatewayCallbackManager;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.ServerResponse;

/**
 * 网关 - Sentinel 网关流控的自定义阻塞返回
 *
 * <p>网关是 WebFlux（响应式），不能用 BlockExceptionHandler，要用
 * {@link GatewayCallbackManager#setBlockHandler} 注册一个返回 ServerResponse 的处理器。
 *
 * <p>说明：
 * <ul>
 *   <li>网关不依赖 fkmall-common（common 里的 spring-boot-starter-web 会和 gateway 冲突），
 *       所以这里没有 R / BizCodeEnume，直接拼 JSON 字符串</li>
 *   <li>依赖里加了 {@code sentinel-spring-cloud-gateway-adapter}，
 *       SentinelGatewayFilter / SentinelGatewayBlockExceptionHandler 由自动配置注册，
 *       这里只覆盖"被限流时返回什么"</li>
 *   <li>网关的资源名是路由 id（product_route、seckill_host_route 等），
 *       在控制台里按路由维度配限流</li>
 * </ul>
 *
 * @author fk
 */
@Configuration
public class FkmallGatewaySentinelConfig {

    /** 和 fkmall-common 里 BizCodeEnume.TO_MANY_REQUEST 的 code/message 保持一致 */
    private static final String TO_MANY_REQUEST_JSON =
            "{\"code\":10002,\"msg\":\"请求流量过大，请稍后再试\"}";

    public FkmallGatewaySentinelConfig() {
        GatewayCallbackManager.setBlockHandler((exchange, ex) -> ServerResponse
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BodyInserters.fromValue(TO_MANY_REQUEST_JSON)));
    }

}
