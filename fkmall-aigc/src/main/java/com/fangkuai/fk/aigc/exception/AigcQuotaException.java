package com.fangkuai.fk.aigc.exception;

/**
 * AIGC - AI 使用次数超过配额
 *
 * @author fk
 */
public class AigcQuotaException extends RuntimeException {

    public AigcQuotaException(String message) {
        super(message);
    }

}
