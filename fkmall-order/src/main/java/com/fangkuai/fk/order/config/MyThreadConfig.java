package com.fangkuai.fk.order.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * @Description: 线程池配置类
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-06-23 20:24
 *
 * 【怎么用】往容器里放了一个 ThreadPoolExecutor Bean，业务里直接注入即可：
 *     @Autowired
 *     private ThreadPoolExecutor executor;
 *   订单确认页的异步编排就是靠它：
 *     CompletableFuture.runAsync(() -> {...}, executor);
 *
 * 【参数从哪来】@EnableConfigurationProperties 把 ThreadPoolConfigProperties 注册成 Bean，
 *   注入到下面的方法参数里，值来自 application.yml 的 fkmall.thread.*。
 *
 * 【一个必须注意的坑】主线程的 ThreadLocal 不会带到线程池线程里，
 *   RequestContextHolder 在 runAsync 里是 null，Feign 拦截器就读不到 Cookie。
 *   所以异步任务里要手动把上下文传过去：
 *     RequestAttributes ra = RequestContextHolder.getRequestAttributes();
 *     CompletableFuture.runAsync(() -> {
 *         RequestContextHolder.setRequestAttributes(ra);
 *         // 这里才能正常发起 Feign 调用
 *     }, executor);
 **/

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
