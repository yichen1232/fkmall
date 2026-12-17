package com.fangkuai.fk.product.vo;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 后台批量审核商品评价入参
 *
 * @author fk
 */
@Data
public class CommentAuditVo {

    @NotEmpty(message = "请至少选择一条评价")
    private List<Long> ids;

    /** 1 显示 / 0 隐藏（隐藏 = 前台看不到，用于屏蔽广告、辱骂、虚假评价） */
    @NotNull(message = "审核状态不能为空")
    private Integer showStatus;
}
