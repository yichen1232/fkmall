package com.fangkuai.fk.seckill.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * 秒杀服务 - Spring Session 配置（骨架，先建空类）
 *
 * <p>学到「秒杀 - 登录检查」那一节再补两个 Bean：
 * <ul>
 *   <li>{@code CookieSerializer}：Cookie 名 {@code FKMSESSION}、域 {@code fkmall.work}。
 *       必须和 auth / cart / order 完全一致，否则认证服务登录写下的 session
 *       在秒杀服务里读不到，现象是「明明登录了，秒杀一直提示未登录」。</li>
 *   <li>{@code springSessionDefaultRedisSerializer}：{@code GenericJackson2JsonRedisSerializer}，
 *       和别的服务一致，session 存进 Redis 的格式才对得上。</li>
 * </ul>
 *
 * <p>对照：{@code com.fangkuai.fk.order.config.FkmallSessionConfig}。
 *
 * @author fk
 */
@Configuration
public class FkmallSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {

        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();

        //放大作用域：必须是本项目的域名和 Cookie 名（fkmall.work / FKMSESSION），
        //和 auth / cart / order / member 保持一致；Cookie 名不一致就读不到登录态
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
