package com.fangkuai.fk.coupon.exception;

import com.fangkuai.common.utils.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 优惠券服务 - 集中异常处理
 *
 * <p>三个约定：
 * <ol>
 *   <li>不写 {@code @ResponseStatus}：HTTP 一律 200，业务结果放在返回体的 code 里。
 *       若返回 4xx/5xx，axios 会走 error 分支，前端只能提示"系统接口xxx异常"，看不到 msg。</li>
 *   <li>业务校验失败用 code=400 + 具体消息，前端 request.js 对 code!==200 会弹 ElNotification。</li>
 *   <li>兜底只给通用文案，异常堆栈进日志，不外泄。</li>
 * </ol>
 *
 * <p>注意 {@code basePackages} 必须是 controller 实际所在的包（本模块是 .controller），
 * 写成别的包名等于这个类不生效 —— 项目里 product 那个 advice 就写的是 .controller，
 * 而它的业务 controller 在 .app 包，所以并没有实际生效。
 *
 * @author fk
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.fangkuai.fk.coupon.controller")
public class CouponExceptionControllerAdvice {

    /**
     * 参数校验失败（VO 上的 @NotNull 等没通过）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R handleValidException(MethodArgumentNotValidException e) {
        BindingResult result = e.getBindingResult();
        Map<String, String> errMap = new HashMap<>();
        result.getFieldErrors().forEach(fe -> errMap.put(fe.getField(), fe.getDefaultMessage()));
        log.warn("参数校验失败: {}", errMap);
        // 只把第一条错误直接展示，其余细节放 data 里
        String first = errMap.values().stream().findFirst().orElse("参数不合法");
        return R.error(400, first).put("data", errMap);
    }

    /**
     * 业务校验失败：service 里 throw new IllegalArgumentException("给运营看的话")
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public R handleBizException(IllegalArgumentException e) {
        log.warn("业务校验失败: {}", e.getMessage());
        return R.error(400, e.getMessage());
    }

    /**
     * 兜底：真异常不把堆栈细节返回给前端
     */
    @ExceptionHandler(Throwable.class)
    public R handleException(Throwable throwable) {
        log.error("系统异常", throwable);
        return R.error(500, "系统繁忙，请稍后再试");
    }
}
