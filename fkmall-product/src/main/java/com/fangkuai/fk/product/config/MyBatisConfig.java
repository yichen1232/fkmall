package com.fangkuai.fk.product.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.fangkuai.common.merchant.MerchantTenantLineInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * MyBatis-Plus 配置
 *
 * 说明：原版用的是 MyBatis-Plus 3.2.0 的 PaginationInterceptor，
 * 该 API 在 3.5.x 已移除，改为 MybatisPlusInterceptor + PaginationInnerInterceptor。
 *
 * 注意：@MapperScan 不在这里配置——它已经放在 FkmallProductApplication 上，
 * 同一个包重复注册两个 MapperScan 会产生冲突。
 *
 * @author fk
 */
@Configuration
@EnableTransactionManagement // 开启事务
public class MyBatisConfig {

    // 分页插件
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 商户数据隔离：必须加在分页插件之前（MyBatis-Plus 官方要求的内层拦截器顺序）
        interceptor.addInnerInterceptor(new MerchantTenantLineInterceptor());
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 设置请求的页面大于最大页后操作，true调回到首页，false继续请求，默认false
        pagination.setOverflow(true);
        // 设置最大单页限制数量，默认500条，-1不受限制
        pagination.setMaxLimit(1000L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
