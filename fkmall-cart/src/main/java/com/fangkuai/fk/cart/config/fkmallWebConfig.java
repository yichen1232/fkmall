package com.fangkuai.fk.cart.config;

import com.fangkuai.fk.cart.interceptor.CartInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 把 CartInterceptor 注册到 Spring MVC
 *
 * 只写 @Component 是不会生效的：HandlerInterceptor 必须通过 addInterceptors 注册，
 * 否则 CartInterceptor.preHandle 根本不会执行，threadLocal 里永远是 null，
 * 购物车一取用户就 NPE（或者抛 getUserInfo 里那个 IllegalStateException）。
 *
 * addPathPatterns("/**")：购物车的所有页面（/cart.html、/addToCart 以及后面的改数量、删除、清空）都要用到当前用户。
 */
@Configuration
@RequiredArgsConstructor
public class fkmallWebConfig implements WebMvcConfigurer {

    private final CartInterceptor cartInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(cartInterceptor).addPathPatterns("/**");
    }
}
