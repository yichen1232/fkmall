package com.fangkuai.fk.coupon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 优惠券服务启动类
 *
 * 注意：包路径需与 renren-generator 生成代码保持一致。
 * 生成 coupon 模块代码时，generator.properties 中应设置
 * moduleName=coupon、tablePrefix=sms_，产物位于 com.fangkuai.fk.coupon.*
 *
 * @author fk
 */

/*
 * @EnableRedisHttpSession 必须加：C 端领券要知道"当前是谁"，
 * 登录态是 auth 服务写进 Redis 的 session，这里要读同一份。
 * 没有它 session 只存本机内存，永远取不到 loginUser。
 * Cookie 名/域/序列化器见 config/FkmallSessionConfig（FKMSESSION / fkmall.work）。
 */
@EnableRedisHttpSession
@EnableDiscoveryClient
@SpringBootApplication
@EnableFeignClients
public class FkmallCouponApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallCouponApplication.class, args);
    }
}
