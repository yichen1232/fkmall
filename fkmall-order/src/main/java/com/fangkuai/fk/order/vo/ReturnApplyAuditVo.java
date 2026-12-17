package com.fangkuai.fk.order.vo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 后台审核退货申请入参
 *
 * @author fk
 */
@Data
public class ReturnApplyAuditVo {

    @NotNull(message = "申请单 id 不能为空")
    private Long id;

    /** 审核结果：1 通过（转退货中） / 3 拒绝 */
    @NotNull(message = "审核结果不能为空")
    private Integer status;

    /** 处理备注，会写进 handle_note */
    private String handleNote;

    /** 回寄地址：审核通过时必填，用户要把货寄到这个地址 */
    private String companyAddress;

    /** 回寄收货人 / 电话：审核通过时一起落库 */
    private String receiveMan;

    private String receivePhone;
}
