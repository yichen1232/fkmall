package com.fangkuai.fk.member.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;


/**
 * @Description: springSession配置类
 * @Created: with IntelliJ IDEA.
 * @createTime: 2020-06-29 13:36
 **/

@Configuration
public class FkmallSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {

        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();

        //放大作用域
        /*
         * 域名和 Cookie 名必须与 auth 服务保持一致。
         * 要和 auth / order / cart 完全一致，否则 member 读不到同一个 session：
         * Cookie 域写成别的域名时，浏览器压根不会把 cookie 发给 member，
         * 于是页面永远取不到登录用户，拦截器一直把人踢回登录页。
         */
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
