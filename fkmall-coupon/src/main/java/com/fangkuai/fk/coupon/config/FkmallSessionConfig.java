package com.fangkuai.fk.coupon.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * 优惠券服务 - Spring Session 配置
 *
 * <p>C 端领券要知道"当前是谁"，登录态是 auth 服务写进 Redis 的 session，
 * 这里必须和 auth / cart / order / member 用**同一个 Cookie 名和域**，否则读不到同一份 session。
 *
 * <p>配套的还有启动类上的 {@code @EnableRedisHttpSession}，
 * 少了它 session 只会存本机内存，永远取不到 loginUser。
 *
 * @author fk
 */
@Configuration
public class FkmallSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();
        // 放大到 fkmall.work 域，子域（fkmall.work / auth.fkmall.work / ...）才会带上同一个 Cookie
        cookieSerializer.setDomainName("fkmall.work");
        cookieSerializer.setCookieName("FKMSESSION");
        cookieSerializer.setCookiePath("/");

        return cookieSerializer;
    }

    /**
     * session 里的对象用 JSON 存：拿到的 loginUser 才能反序列化成 MemberResponseVo，
     * 用 JDK 序列化的话各服务类版本必须完全一致，很容易反序列化失败。
     */
    @Bean
    public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }

}
