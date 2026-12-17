package com.fangkuai.fk.coupon.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 优惠券服务 - xxl-job 执行器配置
 *
 * <p>优惠券的定时任务（到开始时间自动发布）交给 xxl-job 调度中心统一管理：
 * cron、启停、手动触发、执行日志都在 admin 页面配，改调度规则不用重新打包。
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
     * 执行器实例。容器启动完才真正 start：连 admin 注册 + 起 netty 服务，
     * 日志里出现 "xxl-job remoting server start success" 就说明接上了。
     */
    @Bean
    public XxlJobSpringExecutor xxlJobExecutor() {
        log.info(">>>>>>>>>>> fkmall-coupon xxl-job 执行器初始化: admin={}, appname={}, port={}",
                adminAddresses, appname, port);

        XxlJobSpringExecutor xxlJobSpringExecutor = new XxlJobSpringExecutor();
        xxlJobSpringExecutor.setAdminAddresses(adminAddresses);
        xxlJobSpringExecutor.setAccessToken(accessToken);
        // 必须和 admin「执行器管理」里的 AppName 一模一样，否则注册不上
        xxlJobSpringExecutor.setAppname(appname);
        xxlJobSpringExecutor.setAddress(address);
        // 留空会取到本机第一块网卡（可能是 VPN 地址），admin 回连不到，所以 yml 里手写了 IP
        xxlJobSpringExecutor.setIp(ip);
        // 执行器端口：同一台机器上每个执行器必须不同（秒杀 9999，本服务 9998）
        xxlJobSpringExecutor.setPort(port);
        xxlJobSpringExecutor.setLogPath(logPath);
        xxlJobSpringExecutor.setLogRetentionDays(logRetentionDays);

        return xxlJobSpringExecutor;
    }

}
