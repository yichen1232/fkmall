package com.fangkuai.fk.aigc.exception;

import com.fangkuai.common.utils.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * AIGC 服务 - 集中异常处理
 *
 * <p>约定和订单/优惠券服务一致：HTTP 一律 200，业务结果放返回体的 code 里。
 *
 * @author fk
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.fangkuai.fk.aigc.controller")
public class AigcExceptionControllerAdvice {

    /** 参数校验失败（VO 上的 @NotBlank/@Size 没通过） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R handleValidException(MethodArgumentNotValidException e) {
        BindingResult result = e.getBindingResult();
        Map<String, String> errMap = new HashMap<>();
        result.getFieldErrors().forEach(fe -> errMap.put(fe.getField(), fe.getDefaultMessage()));
        log.warn("AIGC 参数校验失败: {}", errMap);
        String first = errMap.values().stream().findFirst().orElse("参数不合法");
        return R.error(400, first).put("data", errMap);
    }

    /** 业务校验失败 */
    @ExceptionHandler(IllegalArgumentException.class)
    public R handleBizException(IllegalArgumentException e) {
        log.warn("AIGC 业务校验失败: {}", e.getMessage());
        return R.error(400, e.getMessage());
    }

    /** 可控的调用失败（如文生图未返回结果），把中文提示带回前端 */
    @ExceptionHandler(IllegalStateException.class)
    public R handleStateException(IllegalStateException e) {
        log.warn("AIGC 调用失败: {}", e.getMessage());
        return R.error(500, e.getMessage());
    }

    /** 兜底：真异常不把堆栈细节返回给前端 */
    @ExceptionHandler(Throwable.class)
    public R handleException(Throwable throwable) {
        log.error("AIGC 系统异常", throwable);
        return R.error(500, "AI 服务繁忙，请稍后再试");
    }

}
