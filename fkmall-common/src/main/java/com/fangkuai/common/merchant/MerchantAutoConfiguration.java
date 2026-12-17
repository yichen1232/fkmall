package com.fangkuai.common.merchant;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * 商户隔离自动装配：把 {@link MerchantHeaderFilter} 注册进所有 Servlet 型微服务。
 *
 * <p>fkmall-common 不在各服务的组件扫描路径（{@code com.fangkuai.fk.xxx}）下，
 * 所以必须走 Spring Boot 自动装配（见 resources/META-INF/spring/...AutoConfiguration.imports），
 * 否则过滤器不会生效。</p>
 *
 * @author fk
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MerchantAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(MerchantHeaderFilter.class)
    public FilterRegistrationBean<MerchantHeaderFilter> merchantHeaderFilter() {
        FilterRegistrationBean<MerchantHeaderFilter> registration = new FilterRegistrationBean<>(new MerchantHeaderFilter());
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        registration.setName("merchantHeaderFilter");
        return registration;
    }
}
