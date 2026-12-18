package com.fangkuai.fk.product.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Spring Session 配置（读取认证服务写下的登录态）
 *
 * 商品服务本身不负责登录，只负责"读懂" session。要能读懂，下面三样必须跟 auth 服务完全一致：
 *   1) Cookie 名：FKMSESSION
 *   2) Cookie 域：.fkmall.work（浏览器在 fkmall.work / item.fkmall.work 都会带上这个 Cookie）
 *   3) Redis 序列化方式：JSON（default 是 JDK 序列化，两边不一致会直接报反序列化错误）
 * 另外 Redis 连接必须是同一个实例 + 同一个 database（本项目统一 db 0，见 application.yml）。
 *
 * 只要有一处不一致，现象都是"登录了但首页还是未登录"，且不报错，很难查。
 */
@Configuration
public class SessionConfig {

    private static final String SESSION_COOKIE_NAME = "FKMSESSION";

    /** 不能写 ".fkmall.work"：Spring Session 3.x 会抛 "Invalid cookie domain"（详见 auth 服务同名类的注释） */
    private static final String SESSION_COOKIE_DOMAIN = "fkmall.work";

    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName(SESSION_COOKIE_NAME);
        serializer.setDomainName(SESSION_COOKIE_DOMAIN);
        serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true);
        return serializer;
    }

    @Bean
    public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }
}
