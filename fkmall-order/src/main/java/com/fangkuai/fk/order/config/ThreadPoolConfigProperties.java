package com.fangkuai.fk.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @Description: 订单线程池参数
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-06-23 20:28
 *
 * 【说明】这个类跟 MyThreadConfig 是一对：
 *   本类只负责把 application.yml 里的 fkmall.thread.* 读成对象，
 *   真正 new 线程池的是 MyThreadConfig 里的 threadPoolExecutor 方法。
 *   激活方式靠 MyThreadConfig 上的 @EnableConfigurationProperties(ThreadPoolConfigProperties.class)，
 *   所以这里不需要 @Component（加了也不会报错，只是多一次重复注册，没必要）。
 *
 * 【yml 对应关系】前缀 fkmall.thread，驼峰转中划线：
 *   coreSize       <- fkmall.thread.core-size
 *   maxSize        <- fkmall.thread.max-size
 *   keepAliveTime  <- fkmall.thread.keep-alive-time
 *   三个都不能缺：缺了对应的 getter 返回 null，MyThreadConfig 里 new ThreadPoolExecutor(null, ...)
 *   会在启动时抛 NullPointerException，服务直接起不来。
 **/

@ConfigurationProperties(prefix = "fkmall.thread")
@Data
public class ThreadPoolConfigProperties {

    private Integer coreSize;

    private Integer maxSize;

    private Integer keepAliveTime;


}
