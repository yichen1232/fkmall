package com.fangkuai.fk.gateway.filter;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import reactor.core.publisher.Mono;

/**
 * 商户身份透传过滤器。
 *
 * <p>背景：商城前台（fk-vue）用 Spring Session 的 Cookie 登录，后台管理端（RuoYi-Vue3）用
 * {@code Authorization: Bearer <token>}。所以<b>只要请求头里带了 Authorization，就说明是后台在访问</b>，
 * 网关据此去 RuoYi 换取"当前这个人属于哪个商户"，再通过 {@code X-Merchant-Id} 传给微服务。</p>
 *
 * <ul>
 *   <li>商户账号 → 注入 {@code X-Merchant-Id: <deptId>}，微服务只查自己的数据；</li>
 *   <li>超级管理员 → 不注入，微服务不过滤，看到全部数据；</li>
 *   <li>前台匿名请求（无 Authorization）→ 直接放过，行为与改造前一致。</li>
 * </ul>
 *
 * <p>RuoYi 不可用时降级为"不注入"，保证后台页面不至于整站 500，日志里会有 warn 提示。</p>
 *
 * @author fk
 */
@Component
public class MerchantContextGatewayFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(MerchantContextGatewayFilter.class);

    /** 与微服务约定的请求头名 */
    private static final String MERCHANT_HEADER = "X-Merchant-Id";

    /** 结果缓存时间：够短，改了角色权限很快能生效 */
    private static final long CACHE_TTL_MILLIS = 60_000L;

    private final WebClient webClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, CachedMerchant> cache = new ConcurrentHashMap<>();

    /** RuoYi 提供的"当前登录人商户"接口，默认走本机 8080 */
    private final String contextUrl;

    public MerchantContextGatewayFilter(WebClient.Builder builder,
                                        @Value("${fkmall.merchant.context-url:http://localhost:8080/merchant/context}") String contextUrl) {
        this.webClient = builder.build();
        this.contextUrl = contextUrl;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // 先抹掉客户端自己塞进来的 X-Merchant-Id，防止有人伪造商户身份
        ServerHttpRequest cleaned = exchange.getRequest().mutate()
                .headers(headers -> headers.remove(MERCHANT_HEADER))
                .build();
        ServerWebExchange cleanedExchange = exchange.mutate().request(cleaned).build();

        String authorization = cleaned.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        String path = cleaned.getURI().getPath();

        // 没有后台令牌（前台商城）、或是若依自己的接口（带了自己的权限体系）→ 不插手
        if (!StringUtils.hasText(authorization) || isRuoyiOwnPath(path)) {
            return chain.filter(cleanedExchange);
        }

        return resolveMerchantId(authorization)
                .map(merchantId -> withMerchantHeader(cleanedExchange, merchantId))
                .defaultIfEmpty(cleanedExchange)
                .flatMap(chain::filter)
                .onErrorResume(e -> {
                    log.warn("换取商户身份失败，按平台视角放行：{}", e.getMessage());
                    return chain.filter(cleanedExchange);
                });
    }

    private boolean isRuoyiOwnPath(String path) {
        return !path.startsWith("/api/")
                || path.startsWith("/api/system/")
                || path.startsWith("/api/monitor/")
                || path.startsWith("/api/tool/")
                || path.startsWith("/api/auth/");
    }

    /** 带缓存地向 RuoYi 查询商户 id；管理员/查不到时返回空 Mono */
    private Mono<Long> resolveMerchantId(String authorization) {
        CachedMerchant cached = cache.get(authorization);
        long now = System.currentTimeMillis();
        if (cached != null && cached.expireAt > now) {
            return cached.merchantId == null ? Mono.empty() : Mono.just(cached.merchantId);
        }

        return webClient.get()
                .uri(contextUrl)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMillis(800))
                .flatMap(body -> {
                    Long merchantId = extractMerchantId(body);
                    cache.put(authorization, new CachedMerchant(merchantId, now + CACHE_TTL_MILLIS));
                    return merchantId == null ? Mono.empty() : Mono.just(merchantId);
                });
    }

    /** 解析 RuoYi 的 {code,msg,data:{merchantId,admin}} 结构 */
    private Long extractMerchantId(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode data = root.path("data");
            if (data.isMissingNode() || data.isNull()) {
                return null;
            }
            JsonNode merchantId = data.path("merchantId");
            return merchantId.isMissingNode() || merchantId.isNull() ? null : merchantId.asLong();
        } catch (Exception e) {
            log.warn("解析商户身份响应失败：{}", e.getMessage());
            return null;
        }
    }

    private ServerWebExchange withMerchantHeader(ServerWebExchange exchange, Long merchantId) {
        if (merchantId == null) {
            return exchange;
        }
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .header(MERCHANT_HEADER, String.valueOf(merchantId))
                .build();
        return exchange.mutate().request(mutated).build();
    }

    @Override
    public int getOrder() {
        // 早于路由过滤器执行，晚于跨域处理
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    private static final class CachedMerchant {
        private final Long merchantId;
        private final long expireAt;

        private CachedMerchant(Long merchantId, long expireAt) {
            this.merchantId = merchantId;
            this.expireAt = expireAt;
        }
    }
}
