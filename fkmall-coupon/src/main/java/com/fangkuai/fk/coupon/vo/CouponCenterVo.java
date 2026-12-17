package com.fangkuai.fk.coupon.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 领券中心的一张券卡片
 *
 * <p>比 CouponEntity 多三个"算出来的"字段：剩余可领、我已领、按钮状态。
 * 这些必须由后端算，前端算会导致两边口径不一致（比如 perLimit 为 0 时按 1 处理）。
 *
 * @author fk
 */
@Data
public class CouponCenterVo {

    private Long couponId;

    private String couponName;

    private String couponImg;

    /** 0 全场赠券 / 1 会员赠券 / 2 购物赠券 / 3 注册赠券 */
    private Integer couponType;

    /** 面额 */
    private BigDecimal amount;

    /** 使用门槛：满多少可用 */
    private BigDecimal minPoint;

    /** 每人限领张数 */
    private Integer perLimit;

    private Integer publishCount;

    private Integer receiveCount;

    /** 剩余可领 = publishCount - receiveCount，最小 0 */
    private Integer remainCount;

    /** 当前会员已领张数；未登录时为 0 */
    private Integer myReceived;

    /** 领取所需会员等级，0 表示不限 */
    private Integer memberLevel;

    /** 可以领取的开始/结束时间 */
    private Date enableStartTime;

    private Date enableEndTime;

    /** 券的生效时间（用券时提示"几号到期"） */
    private Date startTime;

    private Date endTime;

    /**
     * 领取按钮状态：
     * 0 可领 / 1 未开始 / 2 已抢光 / 3 已达限领（本人）
     */
    private Integer status;

    private String statusText;
}
