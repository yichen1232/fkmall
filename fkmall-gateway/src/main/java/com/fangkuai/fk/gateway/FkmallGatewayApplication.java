package com.fangkuai.fk.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 方块商城 - API 网关启动类
 *
 * 统一入口：前端（RuoYi-Vue3）请求 http://localhost:88/api/**，
 * 由本网关按 application.yml 中的 routes 转发到各微服务（lb://fkmall-xxx）。
 *
 * 注意：网关是 WebFlux 响应式栈，不要引入 spring-boot-starter-web。
 *
 * @author fk
 */
@EnableDiscoveryClient
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class FkmallGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallGatewayApplication.class, args);
    }
}
