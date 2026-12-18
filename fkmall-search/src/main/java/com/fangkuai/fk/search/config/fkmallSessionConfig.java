package com.fangkuai.fk.search.config;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Spring Session 配置（检索服务只读登录态）
 *
 * 下面三处必须和 auth / product 完全一致，否则现象是"登录了但检索页还是未登录"：
 *   1) Cookie 名：FKMSESSION（原来写的 FKSESSION 少个 M，会读不到 auth 写的那个 Cookie）
 *   2) Cookie 域：fkmall.work（不能带前导点，Spring Session 3.x 会抛 Invalid cookie domain）
 *   3) 序列化器 bean 名：springSessionDefaultRedisSerializer
 *      Spring Session 是按这个名字找 bean 的（RedisHttpSessionConfiguration 里有 @Qualifier），
 *      方法名叫 redisSerializer 它找不到，就会退回 JDK 序列化，和 auth 写的 JSON 对不上 → 反序列化报错
 */
@Configuration
public class fkmallSessionConfig {

    @Bean
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();
        cookieSerializer.setDomainName("fkmall.work");
        cookieSerializer.setCookieName("FKMSESSION");
        cookieSerializer.setCookiePath("/");
        return cookieSerializer;
    }

    @Bean("springSessionDefaultRedisSerializer")
    public RedisSerializer<Object> redisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }
}
