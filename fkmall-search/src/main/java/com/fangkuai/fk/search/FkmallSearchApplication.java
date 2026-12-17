package com.fangkuai.fk.search;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 检索服务启动类
 *
 * @EnableRedisHttpSession：检索页也要读登录态，session 存 Redis 后
 * 才能和 auth 服务（登录方）共用同一份，配合 config/fkmallSessionConfig 里的 Cookie 配置生效。
 *
 * @author fk
 */
@EnableRedisHttpSession
@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class FkmallSearchApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallSearchApplication.class, args);
    }
}
