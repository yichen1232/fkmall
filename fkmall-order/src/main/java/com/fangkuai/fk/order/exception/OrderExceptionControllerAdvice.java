package com.fangkuai.fk.order.exception;

import com.fangkuai.common.utils.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 订单服务 - 集中异常处理
 *
 * <p>约定和优惠券服务一致：HTTP 一律 200，业务结果放返回体的 code 里。
 * 写 {@code @ResponseStatus(400)} 会让 axios 走 error 分支，前端只能提示"系统接口400异常"，
 * 看不到我们自己写的中文提示。
 *
 * <p>为什么必须有这个类：发货/关单这类接口的校验失败（状态不对、订单不存在）
 * 是靠 {@code throw new IllegalArgumentException("...")} 表达的，
 * 没有全局处理器的话它会变成 Spring 默认的 500 错误页，提示全丢。
 *
 * @author fk
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.fangkuai.fk.order.controller")
public class OrderExceptionControllerAdvice {

    /** 参数校验失败（VO 上的 @NotBlank/@NotNull 没通过） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R handleValidException(MethodArgumentNotValidException e) {
        BindingResult result = e.getBindingResult();
        Map<String, String> errMap = new HashMap<>();
        result.getFieldErrors().forEach(fe -> errMap.put(fe.getField(), fe.getDefaultMessage()));
        log.warn("订单参数校验失败: {}", errMap);
        String first = errMap.values().stream().findFirst().orElse("参数不合法");

        return R.error(400, first).put("data", errMap);
    }

    /** 业务校验失败：service 里 throw new IllegalArgumentException("给运营看的话") */
    @ExceptionHandler(IllegalArgumentException.class)
    public R handleBizException(IllegalArgumentException e) {
        log.warn("订单业务校验失败: {}", e.getMessage());

        return R.error(400, e.getMessage());
    }

    /** 兜底：真异常不把堆栈细节返回给前端 */
    @ExceptionHandler(Throwable.class)
    public R handleException(Throwable throwable) {
        log.error("订单系统异常", throwable);

        return R.error(500, "系统繁忙，请稍后再试");
    }
}
