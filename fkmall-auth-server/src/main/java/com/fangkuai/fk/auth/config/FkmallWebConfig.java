package com.fangkuai.fk.auth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 认证服务 - 视图映射
 *
 * 只做「发一个请求直接跳到某个页面」这种纯跳转，省掉一个空控制器。
 * 注册页 reg.html 没有自己的业务逻辑，所以用视图映射最省事；
 * 登录页 login.html 以后要接登录逻辑，由 LoginController 处理，这里就不要再加，
 * 否则同一个路径会有两个 handler，启动时报 Ambiguous handler methods。
 */
@Configuration
public class FkmallWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/login.html").setViewName("login");
        registry.addViewController("/reg.html").setViewName("reg");

    }
}
