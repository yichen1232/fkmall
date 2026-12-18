package com.fangkuai.fk.cart.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * @Description:    springSession配置类
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-06-29 13:36
 **/

@Configuration
public class fklSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {

        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();

        // 放大作用域：auth / product / search 都写 Domain=fkmall.work，购物车必须一致，
        // 否则浏览器在 fkmall.work 上不会带上认证服务写的那个 Cookie
        // （注意不能写 ".fkmall.work"，Boot 3 的 DefaultCookieSerializer.validateDomain()
        //   会因为首字符是点直接抛 Invalid cookie domain）
        cookieSerializer.setDomainName("fkmall.work");
        // Cookie 名必须和 auth（FkmallAuthServerApplication 那套）完全一致，
        // 认证服务的 Cookie 名是 FKMSESSION，名字不一致就读不到登录用户
        cookieSerializer.setCookieName("FKMSESSION");
        // Path 必须是 /：Spring Session 不写 Path 时浏览器按「当前请求路径的目录」记，
        // 访问 /api/cart/web/list 时可能带不上登录态
        cookieSerializer.setCookiePath("/");

        return cookieSerializer;
    }


    @Bean
    public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }

}
