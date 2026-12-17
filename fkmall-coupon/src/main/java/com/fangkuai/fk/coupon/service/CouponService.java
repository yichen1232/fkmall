package com.fangkuai.fk.coupon.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.coupon.entity.CouponEntity;

import java.util.Map;

/**
 * 优惠券信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
public interface CouponService extends IService<CouponEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 发布 / 下架
     *
     * @param id      券 id
     * @param publish 1 发布 / 2 下架
     * @throws IllegalArgumentException 业务校验不通过，message 直接给前端展示
     */
    void publish(Long id, Integer publish);

    /**
     * 到领取开始时间自动发布：把 publish=0 且已进入领取窗口的券置为 1
     *
     * <p>条件必须是 publish=0 —— 手动下架写的是 2，不能被自动发布翻回来。
     *
     * @return 本次上架的条数（0 表示没有需要发布的了）
     */
    int autoPublish();

    /**
     * C 端领券
     *
     * <p>校验：已发布、在领取时间窗内、没领完、本人在该券上的领取数没超过 perLimit。
     * 并发安全靠「券行锁 + 条件 UPDATE 扣发行量」，不是先查再改。
     *
     * @param couponId       券 id
     * @param memberId       当前登录会员（从 session 取，绝不能信前端传的）
     * @param memberNickName 会员昵称，落明细用；为空时用 "会员{id}" 兜底
     * @throws IllegalArgumentException 业务校验不通过，message 直接给前端展示
     */
    void receive(Long couponId, Long memberId, String memberNickName);

    /**
     * 领券中心列表（C 端）
     *
     * <p>只返回"已发布且还没过领取结束时间"的券，未开始的也返回（前端把按钮置灰），
     * 已抢光/已达本人限领的同样返回，靠 {@code status} 区分按钮状态。
     *
     * @param params   page/limit + couponType（可选，按券类型筛 tab）
     * @param memberId 当前会员，未登录传 null（列表照常出，只是不能领）
     */
    PageUtils listCenter(Map<String, Object> params, Long memberId);
}

