package com.fangkuai.fk.member.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.member.service.MemberStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会员统计（后台「会员管理 → 统计信息」页）
 *
 * <p>和 MemberStatisticsInfoController 的区别：那个是 ums_member_statistics_info 的单表 CRUD，
 * 这个是把多张表的数字聚合出来的看板接口，职责不同，所以单独一个类。
 *
 * <p>会员模块的拦截器对 /member/** 直接放行，后台调用不需要额外 token。
 *
 * @author fk
 */
@RestController
@RequestMapping("/member/statistics")
@RequiredArgsConstructor
public class MemberStatisticsController {

    private final MemberStatisticsService memberStatisticsService;

    /**
     * 概览卡片
     *
     * <p>GET /api/member/statistics/overview
     */
    @GetMapping("/overview")
    public R overview() {
        return R.ok().put("data", memberStatisticsService.overview());
    }

    /**
     * 近 N 天新增会员趋势
     *
     * <p>GET /api/member/statistics/trend?days=7
     */
    @GetMapping("/trend")
    public R trend(@RequestParam(value = "days", defaultValue = "7") Integer days) {
        return R.ok().put("data", memberStatisticsService.trend(days));
    }
}
