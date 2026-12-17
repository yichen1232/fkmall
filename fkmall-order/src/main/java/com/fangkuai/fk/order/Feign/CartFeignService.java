package com.fangkuai.fk.order.Feign;

import com.fangkuai.fk.order.vo.OrderItemVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * 远程调用购物车服务
 *
 * @FeignClient 里的名字必须是 nacos 里注册的服务名，也就是购物车 application.yml 的
 * spring.application.name = fkmall-cart。写成 cart-service 时，
 * 启动能过、编译能过，只有真正发起调用才报：
 *   Load balancer does not have available server for client: cart-service
 *
 * 路径要写购物车 controller 上的完整路径（feign 是服务直连、不过网关，/api 前缀不适用）：
 *   CartController -> @GetMapping("/currentUserCartItems")
 *
 * 这个接口靠 Cookie 识别当前用户（CartInterceptor 从 Cookie 里取 userKey/userId），
 * 所以调用方必须在同一个请求上下文里 —— 异步线程里直接调用会丢 Cookie，
 * 解决办法见 OrderServiceImpl.confirmOrder() 里的 RequestContextHolder 传递。
 */
@FeignClient("fkmall-cart")
public interface CartFeignService {

    @GetMapping("/currentUserCartItems")
    public List<OrderItemVo> getCurrentUserCartItems();
}
