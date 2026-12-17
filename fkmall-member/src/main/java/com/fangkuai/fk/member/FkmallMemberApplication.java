package com.fangkuai.fk.member;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 会员服务启动类
 *
 * 注意：包路径需与 renren-generator 生成代码保持一致。
 * 生成 member 模块代码时，generator.properties 中应设置
 * moduleName=member、tablePrefix=ums_，产物位于 com.fangkuai.fk.member.*
 *
 * @author fk
 */

/*
 * @EnableRedisHttpSession 必须加：
 * 登录态是 auth 服务写进 Redis 的 session，member 这边要"读同一份"才能拿到 loginUser。
 * 没有这个注解，session 只会存在本机内存里，页面永远取不到登录用户，
 * 拦截器就会一直把人踢回登录页。Cookie 名/域/序列化器见 config/FkmallSessionConfig。
 */
@EnableRedisHttpSession
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.fangkuai.fk.member.feign")
public class FkmallMemberApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallMemberApplication.class, args);
    }
}
