package com.fangkuai.fk.aigc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - AIGC 服务启动类
 *
 * <p>只负责 AI 能力（阿里云百炼 DashScope）：文本对话、文生图等。
 * 本模块不连数据库，pom 里排除了 fkmall-common 传递的 mybatis-plus / mysql 驱动；
 * 会话记忆先用进程内内存，后续要持久化时再补 Redis / MySQL。
 *
 * <p>启动类放在 com.fangkuai.fk.aigc 下，才能扫描到 controller / service / config 包。
 *
 * @author fk
 */
@EnableRedisHttpSession
@EnableDiscoveryClient
@EnableFeignClients
@SpringBootApplication
public class FkmallAigcApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallAigcApplication.class, args);
    }

}
