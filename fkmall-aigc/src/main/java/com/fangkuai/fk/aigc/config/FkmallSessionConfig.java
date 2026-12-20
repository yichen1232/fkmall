package com.fangkuai.fk.aigc.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Spring Session 配置：读取商城 C 端登录态（FKMSESSION）
 *
 * <p>必须和 auth / product / order / member 等服务完全一致：
 * Cookie 名 FKMSESSION、Cookie 域 fkmall.work、Redis database 0。
 * 否则 AIGC 服务读不到同一个 session，登录用户会被当成游客（没有会话记录）。
 *
 * @author fk
 */
@Configuration
public class FkmallSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();
        cookieSerializer.setDomainName("fkmall.work");
        cookieSerializer.setCookieName("FKMSESSION");
        cookieSerializer.setCookiePath("/");
        return cookieSerializer;
    }

    @Bean
    public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }

}
