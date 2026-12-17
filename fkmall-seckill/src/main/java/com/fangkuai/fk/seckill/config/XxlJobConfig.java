package com.fangkuai.fk.seckill.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 秒杀服务 - xxl-job 执行器配置
 *
 * <p>秒杀的定时任务（每天把最近 3 天的秒杀场次预热进 Redis）不再用 Spring 的
 * {@code @Scheduled}，改成交给 xxl-job 调度中心统一管理：cron、启停、手动触发、
 * 执行日志、失败告警都在 admin 页面上配，改调度规则不用重新打包。
 *
 * <p>角色划分（别搞反）：
 * <ul>
 *   <li>调度中心 admin：装在虚拟机上，Docker 容器 fkmall-xxl-job-admin，
 *       页面 http://192.168.150.103:8888/xxl-job-admin ，默认账号 admin / 123456</li>
 *   <li>执行器 executor：就是本服务。启动时主动向 admin 注册，
 *       并在本机开一个 netty 端口（默认 9999）等 admin 回调，真正跑 JobHandler 的是这里</li>
 * </ul>
 *
 * <p>轮询配置：admin 地址、accessToken、执行器名、注册方式、端口等都在
 * application.yml 的 {@code xxl.job.*} 下，键名和官方示例保持一致。
 *
 * @author fk
 */
@Slf4j
@Configuration
public class XxlJobConfig {

    @Value("${xxl.job.admin.addresses}")
    private String adminAddresses;

    @Value("${xxl.job.accessToken:}")
    private String accessToken;

    @Value("${xxl.job.executor.appname}")
    private String appname;

    @Value("${xxl.job.executor.address:}")
    private String address;

    @Value("${xxl.job.executor.ip:}")
    private String ip;

    @Value("${xxl.job.executor.port}")
    private int port;

    @Value("${xxl.job.executor.logpath}")
    private String logPath;

    @Value("${xxl.job.executor.logretentiondays}")
    private int logRetentionDays;

    /**
     * 执行器实例。容器启动完（SmartInitializingSingleton.afterSingletonsInstantiated）才会真正
     * start：连 admin 注册 + 起 netty 服务，所以这个 Bean 返回之后日志里才会出现
     * "xxl-job remoting server start success"，没看到就说明依赖或配置少了。
     */
    @Bean
    public XxlJobSpringExecutor xxlJobExecutor() {
        log.info(">>>>>>>>>>> fkmall-seckill xxl-job 执行器初始化: admin={}, appname={}, port={}",
                adminAddresses, appname, port);

        XxlJobSpringExecutor xxlJobSpringExecutor = new XxlJobSpringExecutor();
        // 调度中心地址；多个用逗号隔开
        xxlJobSpringExecutor.setAdminAddresses(adminAddresses);
        // 和执行器注册时的 token；两边不一致 admin 会拒绝注册。现在两边都留空（不校验）
        xxlJobSpringExecutor.setAccessToken(accessToken);
        // 执行器 AppName：必须和 admin「执行器管理」里建的那条一模一样，否则注册不上
        xxlJobSpringExecutor.setAppname(appname);
        // 注册地址：留空则用 ip:port 自动拼（这一项是给容器/NAT 场景手动指定的）
        xxlJobSpringExecutor.setAddress(address);
        // 执行器 IP：留空自动取本机第一块网卡；本机多网卡时（虚拟机网卡 + 真实网卡）
        // 注册上去的 IP 可能不是 admin 能回连的那个，那时就手动填 192.168.150.1
        xxlJobSpringExecutor.setIp(ip);
        // 执行器端口：admin 通过它回调本服务。本机跑多个执行器时必须各不相同
        xxlJobSpringExecutor.setPort(port);
        // 执行日志目录：admin 页面上「执行日志」看的就是这里的文件
        xxlJobSpringExecutor.setLogPath(logPath);
        // 执行日志保留天数，过期由 JobLogFileCleanThread 自动删
        xxlJobSpringExecutor.setLogRetentionDays(logRetentionDays);

        return xxlJobSpringExecutor;
    }

}
