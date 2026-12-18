 package com.fangkuai.fk.order.config;


 import com.fangkuai.fk.order.interceptor.LoginUserInterceptor;
 import org.springframework.beans.factory.annotation.Autowired;
 import org.springframework.context.annotation.Configuration;
 import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
 import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

 /**
  * @Description:
  * @Created: with IntelliJ IDEA.
  * @author: 夏沫止水
  * @createTime: 2020-07-02 18:38
  **/

 @Configuration
 public class OrderWebConfig implements WebMvcConfigurer {

     @Autowired
     private LoginUserInterceptor loginUserInterceptor;

     @Override
     public void addInterceptors(InterceptorRegistry registry) {
         /*
          * 仍然拦 /**，不做路径白名单。
          *
          * 后台（RuoYi）请求和 C 端会员请求的区分放在 LoginUserInterceptor 里做：
          *   - 带有效 RuoYi 管理员 token（Authorization: Bearer xxx + Redis 里有 login_tokens:<uuid>）
          *     且路径属于后台管理端接口 -> 放行；
          *   - 否则按商城会员 session 校验，未登录 302 到 auth.fkmall.work/login.html。
          *
          * 这样做的好处：订单/订单明细/退货/订单设置这些后台页面一次性都能用，
          * 不用给每个接口单独加白名单（白名单加多了等于没鉴权）。
          */
         registry.addInterceptor(loginUserInterceptor).addPathPatterns("/**");
     }
 }
