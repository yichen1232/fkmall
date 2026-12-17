package com.fangkuai.fk.gateway.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 网关统一后台鉴权过滤器
 *
 * 解决什么问题：
 *   RuoYi 管理端和商城 C 端共用一套网关（都走 /api/**）。
 *   C 端用会员 session（JSESSIONID/FKMSESSION），后台用 RuoYi 的 JWT（Authorization: Bearer xxx）。
 *   以前网关什么都不校验，管理端的 token 是真是假全靠各微服务自己判断——
 *   而大多数微服务（product / coupon / ware / member）根本没写判断，后台接口等于全开放。
 *
 * 现在的规则（只对 /api/** 生效）：
 *   1. 先无条件删掉客户端可能自己塞的 X-Admin-User / X-Admin-Request，防止伪造后台身份；
 *   2. 没带 Authorization 的请求 = C 端请求，原样放行（会员身份由各微服务的 session 校验负责）；
 *   3. 带了 Authorization: Bearer xxx 的请求 = 后台请求，必须过这一关：
 *        JWT payload 里取出 login_user_key（uuid）-> 查 Redis 的 login_tokens:<uuid>
 *        存在 -> 放行，并把 X-Admin-Request: true / X-Admin-User: <uuid> 透给下游
 *        不存在/格式不对/Redis 异常 -> 直接 401，不往下游发
 *
 * 为什么只解析 payload 不验签：
 *   放行凭据是 Redis 里那条真实的登录态，伪造 uuid 在 Redis 里查不到；
 *   这样网关也不需要持有 RuoYi 的 token.secret，少一处密钥扩散。
 *
 * 为什么不在这里拦「后台专用路径」：
 *   /api/product/**、/api/coupon/** 这类路径 C 端也在用，无法靠路径区分后台与前台。
 *   所以网关只负责「带了后台 token 就必须是有效的」，并给下游一个可信的 X-Admin-Request 标记；
 *   某个接口是否只允许后台调用，由该服务自己按这个标记判断（order 服务就是这么做的）。
 *
 * 注意：Redis 必须和 ruoyi-admin 同一个 database（这里都是 0），否则永远查不到 key。
 */
@Slf4j
@Component
public class AdminAuthGatewayFilter implements GlobalFilter, Ordered {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    /** 透给下游的两个头 */
    private static final String ADMIN_USER_HEADER = "X-Admin-User";
    private static final String ADMIN_REQUEST_HEADER = "X-Admin-Request";

    /** 与 ruoyi-common 的 CacheConstants.LOGIN_TOKEN_KEY 保持一致 */
    private static final String RUOYI_TOKEN_KEY_PREFIX = "login_tokens:";
    /** RuoYi 登录时写进 JWT 的 claim 名 */
    private static final String RUOYI_UUID_CLAIM = "login_user_key";

    /** 只处理接口请求，SPA 静态资源、支付回调这些不碰 */
    private static final String API_PATH_PREFIX = "/api";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AdminAuthGatewayFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        ServerHttpRequest request = exchange.getRequest();

        // 1. 先清掉客户端自带的「后台身份」头：不清理的话谁都能自己加一个 X-Admin-Request: true
        ServerHttpRequest cleanRequest = request.mutate()
                .headers(headers -> {
                    headers.remove(ADMIN_USER_HEADER);
                    headers.remove(ADMIN_REQUEST_HEADER);
                })
                .build();
        ServerWebExchange cleanExchange = exchange.mutate().request(cleanRequest).build();

        // 2. 只管 /api/**
        if (!cleanRequest.getURI().getPath().startsWith(API_PATH_PREFIX)) {
            return chain.filter(cleanExchange);
        }

        // 3. 没带 Bearer token：C 端请求，交给下游按会员 session 判断
        String authorization = cleanRequest.getHeaders().getFirst(AUTHORIZATION_HEADER);
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return chain.filter(cleanExchange);
        }

        // 4. 带了后台 token：必须有效
        String uuid = readUuidFromJwt(authorization.substring(BEARER_PREFIX.length()).trim());
        if (uuid == null || uuid.isEmpty()) {
            return unauthorized(cleanExchange, "管理员凭证格式不正确，请重新登录");
        }

        String tokenKey = RUOYI_TOKEN_KEY_PREFIX + uuid;
        return redisTemplate.hasKey(tokenKey)
                // Redis 异常按「无效」处理（fail-closed），不能让鉴权组件故障变成放行
                .onErrorResume(e -> {
                    log.error("【网关鉴权】查询 Redis 失败，按未授权处理 key={}", tokenKey, e);
                    return Mono.just(Boolean.FALSE);
                })
                .flatMap(valid -> {
                    if (!Boolean.TRUE.equals(valid)) {
                        log.info("【网关鉴权】管理员 token 已失效 uuid={}, path={}", uuid, cleanRequest.getURI().getPath());
                        return unauthorized(cleanExchange, "管理员登录已失效，请重新登录");
                    }
                    ServerHttpRequest adminRequest = cleanRequest.mutate()
                            .header(ADMIN_USER_HEADER, uuid)
                            .header(ADMIN_REQUEST_HEADER, "true")
                            .build();
                    return chain.filter(cleanExchange.mutate().request(adminRequest).build());
                });
    }

    /** 从 JWT 的第二段（payload）里取 login_user_key，不验签（凭据真伪由 Redis 判定） */
    private String readUuidFromJwt(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) {
                return null;
            }
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode node = objectMapper.readTree(payload);
            JsonNode claim = node.get(RUOYI_UUID_CLAIM);
            return claim == null ? null : claim.asText();
        } catch (Exception e) {
            log.debug("【网关鉴权】JWT 解析失败", e);
            return null;
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"code\":401,\"msg\":\"" + message + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /**
     * 尽量靠前：在路由转发、限流之前就挡掉无效的后台凭证，
     * 免得无效请求继续占用下游连接。CorsWebFilter 是 WebFilter，比这里更靠外，
     * 所以 401 响应照样带跨域头，管理端前端能正常拿到 msg。
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
