package com.fangkuai.fk.coupon.vo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 优惠券发布 / 下架入参
 *
 * @author fk
 */
@Data
public class CouponPublishVo {

    /**
     * 1 发布 / 2 下架
     */
    @NotNull(message = "publish 不能为空")
    private Integer publish;
}
