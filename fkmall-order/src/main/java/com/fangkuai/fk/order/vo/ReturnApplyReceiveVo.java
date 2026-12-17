package com.fangkuai.fk.order.vo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 后台确认收到退货入参
 *
 * @author fk
 */
@Data
public class ReturnApplyReceiveVo {

    @NotNull(message = "申请单 id 不能为空")
    private Long id;

    /** 收货人，为空时落 admin */
    private String receiveMan;

    /** 收货备注（比如"外包装破损，已拍照留证"） */
    private String receiveNote;
}
