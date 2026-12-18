package com.fangkuai.fk.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 认证服务启动类
 *
 * 认证服务后面要承担：注册、登录、社交登录（微信 OAuth2）、单点登录。
 * 现在只是能空跑起来的壳，feign 包还没建，@EnableFeignClients 扫不到东西也不会报错。
 *
 * @EnableRedisHttpSession：session 交给 Redis 存，配合 config/SessionConfig 里的
 * Cookie 域（.fkmall.work）和 Cookie 名（FKMSESSION），实现跨子域、跨服务的单点登录。
 *
 * @author fk
 */

@EnableRedisHttpSession
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.fangkuai.fk.auth.feign")
public class FkmallAuthServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallAuthServerApplication.class, args);
    }
}
