package com.fangkuai.fk.thirdparty;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 方块商城 - 第三方服务启动类
 *
 * 本模块不连数据库，所以 pom 里把 fkmall-common 传递过来的 mybatis-plus / mysql 驱动排除了，
 * 否则 DataSourceAutoConfiguration 会因为找不到数据库配置而启动失败。
 *
 * 启动类放在 com.fangkuai.fk.thirdparty 下，才能扫描到后续 controller / component 包。
 *
 * @author fk
 */
@EnableDiscoveryClient
@SpringBootApplication
public class FkmallThirdPartyApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallThirdPartyApplication.class, args);
    }

}
