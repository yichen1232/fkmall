package com.fangkuai.fk.product.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 线程池配置类
 *
 * 商品详情页要查 SKU 基本信息、图片、销售属性、规格参数、库存……这些库互不依赖，
 * 串行执行就是累加耗时，所以交给线程池并行。把 ThreadPoolExecutor 交给 Spring 管理后，
 * SkuInfoServiceImpl 才能构造器注入它，再用 CompletableFuture.supplyAsync(..., executor) 编排。
 *
 * 7 个构造参数对应 JDK 的 threadPoolExecutor：
 * corePoolSize、maximumPoolSize、keepAliveTime、unit、workQueue、threadFactory、handler
 *
 * 队列用 LinkedBlockingDeque(100000) 而不是无界队列：容量给得很大但仍有上界，
 * 队列真被塞满时由 AbortPolicy 直接抛异常，而不是把内存撑爆。
 */
@EnableConfigurationProperties(ThreadPoolConfigProperties.class)
@Configuration
public class MyThreadConfig {

    @Bean
    public ThreadPoolExecutor threadPoolExecutor(ThreadPoolConfigProperties pool) {
        return new ThreadPoolExecutor(
                pool.getCoreSize(),
                pool.getMaxSize(),
                pool.getKeepAliveTime(),
                TimeUnit.SECONDS,
                new LinkedBlockingDeque<>(100000),
                Executors.defaultThreadFactory(),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

}
