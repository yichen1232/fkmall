package com.fangkuai.fk.coupon.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * MyBatis-Plus 配置
 *
 * 分页插件必须有，否则生成的 ServiceImpl 里
 * new Query&lt;T&gt;().getPage(params) 拿不到 IPage 分页效果：
 * 没有插件时 MyBatis-Plus 会忽略分页参数、把全表查出来。
 *
 * @author fk
 */
@Configuration
@EnableTransactionManagement // 开启事务
@MapperScan("com.fangkuai.fk.coupon.dao")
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
