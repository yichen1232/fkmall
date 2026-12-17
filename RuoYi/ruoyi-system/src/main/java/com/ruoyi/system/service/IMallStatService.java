package com.ruoyi.system.service;

import java.util.Map;

/**
 * 平台统计（首页看板：用户数量 / 商家数量 + 趋势）
 */
public interface IMallStatService {

    /**
     * 首页统计
     *
     * @param range 时间区间：today / 7d / month / lastMonth / year / lastYear
     * @return memberTotal、merchantTotal、newMemberCount、newMerchantCount、labels、memberSeries、merchantSeries
     */
    Map<String, Object> overview(String range);
}
