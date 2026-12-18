package com.fangkuai.fk.cart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 购物车服务启动类
 *
 * 购物车后面要承担：加入购物车、购物车列表、修改数量/勾选、删除、清空，
 * 以及"离线购物车（没登录，按 user-key 存）"和"在线购物车（登录后按 userId 存）"两类数据。
 *
 * @EnableRedisHttpSession：session 交给 Redis 存，配合 config/SessionConfig 里的
 * Cookie 域（fkmall.work）和 Cookie 名（FKMSESSION），才能读到认证服务写下的登录用户。
 *
 * @EnableFeignClients：feign 包（com.fangkuai.fk.cart.feign）现在还没建，
 * 扫不到 Feign 接口也不会报错，等那一节加上 ProductFeignService 就能直接用。
 *
 * @author fk
 */
@EnableRedisHttpSession
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.fangkuai.fk.cart.feign")
@SpringBootApplication
public class FkmallCartApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallCartApplication.class, args);
    }

}
