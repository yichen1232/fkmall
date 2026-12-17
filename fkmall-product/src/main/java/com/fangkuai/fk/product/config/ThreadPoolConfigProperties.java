package com.fangkuai.fk.product.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 线程池参数，绑定 application.yml 里的 fkmall.thread.*
 *
 * 这里不加 @Component：由 MyThreadConfig 上的 @EnableConfigurationProperties 注册，
 * 避免被组件扫描重复注册一次。
 */
@ConfigurationProperties(prefix = "fkmall.thread")
@Data
public class ThreadPoolConfigProperties {

    /** 核心线程数：一直保留的线程个数 */
    private Integer coreSize;

    /** 最大线程数：核心线程占满且队列也满时，最多能扩到的线程数 */
    private Integer maxSize;

    /** 空闲线程存活时间（单位见 MyThreadConfig 里的 TimeUnit.SECONDS） */
    private Integer keepAliveTime;

}
