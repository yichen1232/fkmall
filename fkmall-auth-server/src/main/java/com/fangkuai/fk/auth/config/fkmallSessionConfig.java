package com.fangkuai.fk.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Spring Session 配置（单点登录）
 *
 * 默认各微服务的 session 在自己内存里，登录态只对自己有效。引入 spring-session-data-redis 后
 * session 存 Redis，再配合下面两点就能跨服务共享：
 *   1) Cookie 名 + Cookie 域统一：浏览器在 auth.fkmall.work 登录后，访问 fkmall.work /
 *      item.fkmall.work 也会带上同一个 FKMSESSION；
 *   2) Redis 序列化方式统一：默认 JDK 序列化跨服务读会失败，统一成 JSON。
 *
 * 其他服务（product / search）要能读到同一份 session，下面三样必须完全一致：
 *   Cookie 名 FKMSESSION、Cookie 域 fkmall.work、序列化器 bean 名 springSessionDefaultRedisSerializer，
 * 外加同一个 Redis database。只要有一处不一致，现象都是"登录了但页面没变化"且不报错。
 */
@Configuration
public class fkmallSessionConfig {

    /** 全局 Cookie 名：不能用默认的 JSESSIONID，否则各服务互相覆盖 */
    private static final String SESSION_COOKIE_NAME = "FKMSESSION";

    /**
     * Cookie 域：不能写 ".fkmall.work"
     *
     * Spring Session 3.x 的 DefaultCookieSerializer.validateDomain() 会抛
     * "Invalid cookie domain: .fkmall.work"（这是 2.x 时代的同域写法）。
     * 按 RFC 6265，Domain=fkmall.work 本身就覆盖所有子域。
     */
    private static final String SESSION_COOKIE_DOMAIN = "fkmall.work";

    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();
        cookieSerializer.setCookieName(SESSION_COOKIE_NAME);
        cookieSerializer.setDomainName(SESSION_COOKIE_DOMAIN);
        cookieSerializer.setCookiePath("/");
        // HttpOnly：JS 读不到，降低 XSS 偷 session 的风险
        cookieSerializer.setUseHttpOnlyCookie(true);
        return cookieSerializer;
    }

    /**
     * session 在 Redis 里的序列化方式
     *
     * bean 名必须是 springSessionDefaultRedisSerializer：Spring Session 按这个名字找序列化器
     * （RedisHttpSessionConfiguration 里有 @Qualifier），方法名叫 redisSerializer 它找不到，
     * 就会退回 JDK 序列化，和别的服务写的 JSON 对不上，直接反序列化报错。
     */
    @Bean("springSessionDefaultRedisSerializer")
    public RedisSerializer<Object> redisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }
}
