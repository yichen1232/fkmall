package com.fangkuai.fk.seckill;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * 方块商城 - 秒杀服务启动类
 *
 * 秒杀服务后面要承担：定时把近 3 天上架的秒杀场次+关联 sku 预热进 Redis、
 * 商品页展示当前可参与的秒杀、根据 skuId 查秒杀信息、
 * 秒杀开始时的限流 + 扣减库存（Redis 信号量）+ 发送异步下单消息。
 *
 * 注意：本服务一个数据表都不查，所以没有配 spring.datasource，
 *       依赖里也把 mybatis-plus 排掉了（见 pom.xml）。
 *
 * @EnableRedisHttpSession：session 交给 Redis 存，配合 config 里的
 *   Cookie 名（FKMSESSION）和域（fkmall.work），才能读到认证服务写下的登录用户。
 *
 * @EnableFeignClients：feign 包（com.fangkuai.fk.seckill.feign）现在还没建，
 *   扫不到 Feign 接口也不会报错，等那一节加上 CouponFeignService / ProductFeignService 就能直接用。
 *
 * @author fk
 */
@EnableRedisHttpSession
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.fangkuai.fk.seckill.feign")
@SpringBootApplication
public class FkmallSeckillApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallSeckillApplication.class, args);
    }

}
