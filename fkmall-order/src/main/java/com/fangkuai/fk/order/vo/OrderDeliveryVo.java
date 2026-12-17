package com.fangkuai.fk.order.vo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台发货入参
 *
 * @author fk
 */
@Data
public class OrderDeliveryVo {

    @NotBlank(message = "订单号不能为空")
    private String orderSn;

    @NotBlank(message = "物流公司不能为空")
    private String deliveryCompany;

    @NotBlank(message = "物流单号不能为空")
    private String deliverySn;

    /** 备注，会写进操作历史 */
    private String note;
}
