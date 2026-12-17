package com.fangkuai.fk.coupon.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.coupon.entity.CouponHistoryEntity;
import com.fangkuai.fk.coupon.vo.MyCouponVo;

import java.util.List;
import java.util.Map;

/**
 * 优惠券领取历史记录
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
public interface CouponHistoryService extends IService<CouponHistoryEntity> {

    /**
     * 条件分页
     *
     * <p>支持的筛选参数（都可选）：key、couponId、memberId、memberNickName、
     * getType、useType、orderSn、startTime、endTime，
     * 另有分页 page/limit 与排序 sidx/sord。
     */
    PageUtils queryPage(Map<String, Object> params);

    /**
     * 按券统计发放情况
     *
     * @param couponId 券 id
     * @return 固定四个 key：received（发放总数）、unused、used、expired
     */
    Map<String, Long> statistics(Long couponId);

    /**
     * C 端「我的优惠券」：发放记录 + 券面信息
     *
     * @param memberId 当前登录会员
     * @return 按领取时间倒序；没有记录返回空集合（不要返回 null）
     */
    List<MyCouponVo> listMine(Long memberId);

}
