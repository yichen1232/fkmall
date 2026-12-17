package com.fangkuai.fk.coupon.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * C 端「我的优惠券」一行：发放记录 + 券面信息
 *
 * @author fk
 */
@Data
public class MyCouponVo {

    /** 发放记录 id（领取流水，不是券 id） */
    private Long historyId;

    private Long couponId;

    private String couponName;

    private String couponImg;

    /** 面额 */
    private BigDecimal amount;

    /** 使用门槛 */
    private BigDecimal minPoint;

    /** 获取方式：0 后台赠送 / 1 主动领取 */
    private Integer getType;

    /** 使用状态：0 未使用 / 1 已使用 / 2 已过期 */
    private Integer useType;

    /** 领取时间 */
    private Date createTime;

    /** 使用时间 */
    private Date useTime;

    /** 券的生效时间（前端提示"几号过期"用） */
    private Date startTime;

    private Date endTime;

    /** 领取所需会员等级，0 表示不限 */
    private Integer memberLevel;
}
