package com.fangkuai.fk.product.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Redisson 配置（分布式锁）
 *
 * <p>所有分布式锁功能都通过注入 {@link RedissonClient} 使用，
 * 例如 {@code redissonClient.getLock("lock:product:1")}。
 *
 * <p>为什么不用 redisson-spring-boot-starter：
 * starter 会自动配置 RedisConnectionFactory（由 Redisson 接管），
 * 把项目里已经配好的 Jedis 客户端挤掉，还会带进 redisson-spring-data-xx 与 Spring Data Redis 版本绑定。
 * 只用裸 redisson 依赖 + 手写这个 Bean，就能和现有的 StringRedisTemplate（Jedis）并存。
 *
 * <p>注意：Redisson 内部也用 Netty，会引入少量堆外内存占用；
 * 单机场景只有一两条连接，一般不会再触发 OutOfDirectMemoryError。真遇到可以给
 * {@code config.setNettyThreads(2)} 或加启动参数 {@code -Dio.netty.maxDirectMemory=0}。
 *
 * @author fk
 */
@Configuration
public class MyRedissonConfig {

    /**
     * 所有 Redisson 的使用都是通过 RedissonClient 这个实例
     *
     * @Bean(destroyMethod = "shutdown")：容器关闭时释放 Redisson 的连接与线程，
     * 不写的话进程退出时会留下 Netty 线程，导致服务重启慢或端口占用。
     */
    @Value("${spring.data.redis.host:127.0.0.1}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redisson() throws IOException {
        // 1、创建配置
        Config config = new Config();
        SingleServerConfig server = config.useSingleServer()
                .setAddress("redis://" + redisHost + ":" + redisPort);
        // 地址和密码统一走 spring.data.redis.*，部署时由 Nacos 配置覆盖，不再写死 IP
        if (redisPassword != null && !redisPassword.isEmpty()) {
            server.setPassword(redisPassword);
        }

        // 2、根据 Config 创建出 RedissonClient 实例
        // Redis url should start with redis:// or rediss://
        RedissonClient redissonClient = Redisson.create(config);
        return redissonClient;
    }
}
