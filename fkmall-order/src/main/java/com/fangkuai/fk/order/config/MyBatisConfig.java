package com.fangkuai.fk.order.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * MyBatis-Plus 配置（订单服务）
 *
 * 旧版用的是 PaginationInterceptor，这个类在 MyBatis-Plus 3.5.9 里已被删掉，
 * 现在分页插件是 MybatisPlusInterceptor + PaginationInnerInterceptor，
 * 而且 PaginationInnerInterceptor 被拆到了 mybatis-plus-jsqlparser 模块（common 里已经引了）。
 *
 * 没有分页插件的话，ServiceImpl 里 new Query<T>().getPage(params) 不会真的分页，
 * MyBatis-Plus 会忽略分页参数把全表查出来。
 *
 * @author fk
 */
@Configuration
@EnableTransactionManagement // 开启事务
@MapperScan("com.fangkuai.fk.order.dao")
public class MyBatisConfig {

    // 分页插件
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 设置请求的页面大于最大页后操作，true调回到首页，false继续请求，默认false
        pagination.setOverflow(true);
        // 设置最大单页限制数量，默认500条，-1不受限制
        pagination.setMaxLimit(1000L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
