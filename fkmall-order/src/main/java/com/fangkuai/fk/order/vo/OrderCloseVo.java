package com.fangkuai.fk.order.vo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台关闭订单入参
 *
 * @author fk
 */
@Data
public class OrderCloseVo {

    @NotBlank(message = "订单号不能为空")
    private String orderSn;

    /** 关单原因，会写进操作历史 */
    private String note;
}
