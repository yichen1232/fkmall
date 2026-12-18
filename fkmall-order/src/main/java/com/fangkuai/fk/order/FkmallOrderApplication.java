package com.fangkuai.fk.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 订单服务启动类
 *
 * 注意：包路径需与 renren-generator 生成代码保持一致。
 * 生成 order 模块代码时，generator.properties 中应设置
 * moduleName=order、tablePrefix=oms_，产物位于 com.fangkuai.fk.order.*
 *
 * @EnableRedisHttpSession：session 交给 Redis 存。
 *   不加这个注解，request.getSession() 拿到的是 Tomcat 自己的本地 session，
 *   而认证服务登录时把用户写进的是 Redis 里的 Spring Session，两边不是同一个东西，
 *   LoginUserInterceptor 永远取到 null，一进确认页就被弹回登录页。
 *   配套三样必须和 auth / cart 完全一致（见 config/FkmallSessionConfig）：
 *     Cookie 名 FKMSESSION、Cookie 域 fkmall.work、Redis database 0
 *
 * @EnableScheduling：可靠消息的补发任务（mq/MessageResendScheduler 上的 @Scheduled）靠它生效。
 *   漏了这个注解不会报错，只是定时任务永远不跑 —— 消息投递失败也没人补发，非常难查。
 *
 * @author fk
 */
@EnableRedisHttpSession
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class FkmallOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallOrderApplication.class, args);
    }
}
