package com.fangkuai.fk.ware;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 方块商城 - 仓储服务启动类
 *
 * 注意：包路径需与 renren-generator 生成代码保持一致。
 * 生成 ware 模块代码时，generator.properties 中应设置
 * moduleName=ware、tablePrefix=wms_，产物位于 com.fangkuai.fk.ware.*
 *
 * @author fk
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class FkmallWareApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallWareApplication.class, args);
    }
}
