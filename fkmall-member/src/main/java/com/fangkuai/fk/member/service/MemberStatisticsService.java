package com.fangkuai.fk.member.service;

import java.util.List;
import java.util.Map;

/**
 * 会员统计（后台「统计信息」页）
 *
 * <p>数据来源：
 * <ul>
 *   <li>会员总数 / 新增：ums_member</li>
 *   <li>订单数、消费额、领券数、评价数：ums_member_statistics_info（会员维度汇总表）</li>
 * </ul>
 * 注意订单明细在 fk_oms，会员服务不跨库查 —— 用汇总表的数字，
 * 汇总表由订单完成后的异步任务（或定时任务）维护。
 *
 * @author fk
 */
public interface MemberStatisticsService {

    /**
     * 概览卡片
     *
     * @return totalMembers/newMembers7d/totalIntegration/totalOrders/totalConsume/totalCoupons
     */
    Map<String, Object> overview();

    /**
     * 近 N 天新增会员趋势（没数据的日期补 0，前端画图不用自己补）
     *
     * @return [{ "date": "2026-12-01", "count": 3 }, ...]
     */
    List<Map<String, Object>> trend(int days);
}
