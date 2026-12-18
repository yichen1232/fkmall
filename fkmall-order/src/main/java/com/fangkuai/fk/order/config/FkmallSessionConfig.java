package com.fangkuai.fk.order.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;


 /**
  * @Description: springSession配置类
  * @Created: with IntelliJ IDEA.
  * @author: 夏沫止水
  * @createTime: 2020-06-29 13:36
  **/

 @Configuration
 public class FkmallSessionConfig {

     @Bean
     public CookieSerializer cookieSerializer() {

         DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();

         //放大作用域
         cookieSerializer.setDomainName("fkmall.work");
         cookieSerializer.setCookiePath("/");
         // Cookie 名必须和 auth（fkmallSessionConfig）、cart（fklSessionConfig）完全一致。
         // 认证服务写的是 FKMSESSION，Cookie 名不一致 → 订单服务读不到登录用户。
         // 现象：已经登录了，一进确认页还是被弹回登录页。

         // 也不能写 ".fkmall.work"：Spring Session 3.x 的 validateDomain() 会因为首字符是点直接抛
         // Invalid cookie domain（旧的 2.x 时代写法）
         cookieSerializer.setCookieName("FKMSESSION");

         return cookieSerializer;
     }


     @Bean
     public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
         return new GenericJackson2JsonRedisSerializer();
     }

 }
