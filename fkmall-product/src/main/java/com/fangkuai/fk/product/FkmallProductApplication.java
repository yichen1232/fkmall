package com.fangkuai.fk.product;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 方块商城 - 商品服务启动类
 *
 * 注意：包路径必须与 renren-generator 生成代码的包路径保持一致。
 * generator.properties 中 package=com.fangkuai.fk、moduleName=product，
 * 生成物位于 com.fangkuai.fk.product.{controller,dao,entity,service}，
 * 启动类放在 com.fangkuai.fk.product 下才能被组件扫描覆盖。
 *
 * @author fk
 */
@MapperScan("com.fangkuai.fk.product.dao")
@EnableDiscoveryClient
@SpringBootApplication
@EnableFeignClients(basePackages = "com.fangkuai.fk.product.feign")
public class FkmallProductApplication {

    public static void main(String[] args) {
        SpringApplication.run(FkmallProductApplication.class, args);
    }

}
