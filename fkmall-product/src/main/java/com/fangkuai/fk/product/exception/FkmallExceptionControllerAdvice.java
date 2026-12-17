package com.fangkuai.fk.product.exception;

import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.common.utils.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 集中处理商品服务的异常
 *
 * <p>注意 basePackages：这里必须写 <b>com.fangkuai.fk.product</b>（整个服务），
 * 不能只写 .controller —— 后台业务 controller 在 .app 包、C 端在 .web 包，
 * 只写 .controller 的话等于这个处理器根本没生效。
 *
 * <p>约定：HTTP 一律 200，业务结果放返回体的 code 里。
 * 写 @ResponseStatus(400) 会让 axios 走 error 分支，前端只能提示"系统接口400异常"。
 *
 * @Description:  集中处理所有异常
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-05-27 17:14
 **/

@Slf4j
@RestControllerAdvice(basePackages = "com.fangkuai.fk.product")
public class FkmallExceptionControllerAdvice {

    /**
     * 参数非法（效验参数）异常 MethodArgumentNotValidException
     * @param e
     * @return
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R handleValidException(MethodArgumentNotValidException e) {
        log.error("数据效验出现问题{},异常类型{}",e.getMessage(),e.getClass());
        BindingResult bindingResult = e.getBindingResult();

        Map<String,String> errMap = new HashMap<>();
        bindingResult.getFieldErrors().forEach((fieldError) -> {
            errMap.put(fieldError.getField(),fieldError.getDefaultMessage());
        });
        return R.error(BizCodeEnume.VAILD_EXCEPTION.getCode(),BizCodeEnume.VAILD_EXCEPTION.getMessage())
                .put("data",errMap);
    }

    /**
     * 业务校验失败：service 里 throw new IllegalArgumentException("给运营看的话")
     *
     * <p>返回 code=400 + 具体消息，前端 request.js 会把它弹成通知；
     * 被 Throwable 兜底接住的话只会显示"系统未知异常"，等于提示全丢。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public R handleBizException(IllegalArgumentException e) {
        log.warn("商品服务业务校验失败: {}", e.getMessage());

        return R.error(400, e.getMessage());
    }


    @ExceptionHandler(value = Throwable.class)
    public R handleException(Throwable throwable) {

        log.error("错误异常{}",throwable);

        return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(),BizCodeEnume.UNKNOW_EXCEPTION.getMessage());
    }

}
