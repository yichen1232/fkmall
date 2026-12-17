package com.ruoyi.system.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ruoyi.system.mapper.MallStatMapper;
import com.ruoyi.system.service.IMallStatService;

/**
 * 平台统计实现
 *
 * <p>口径：
 * <ul>
 *   <li>用户数量 = 商城会员总数（{@code fk_ums.ums_member}），不是若依后台账号数；</li>
 *   <li>商家数量 = 有 {@code merchant} 角色账号的部门数（见 {@code MerchantController} 的商户建模）；</li>
 *   <li>柱状图是「区间内新增」，按天分桶；今年/去年按月份分桶，避免 365 根柱子挤成一团。</li>
 * </ul>
 *
 * <p>时间区间和订单看板（{@code /order/order/dashboard}）保持同一套：左闭右开 {@code [start, end)}。
 */
@Service
public class MallStatServiceImpl implements IMallStatService {

    /** 按天分桶的格式 */
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("MM-dd");
    /** 按月分桶的格式 */
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");
    /** 和 SQL 里 date_format 的写法保持一致 */
    private static final String DAY_PATTERN = "%m-%d";
    private static final String MONTH_PATTERN = "%Y-%m";

    @Autowired
    private MallStatMapper mallStatMapper;

    @Override
    public Map<String, Object> overview(String range) {
        String key = (range == null || range.isEmpty()) ? "today" : range;

        LocalDate today = LocalDate.now();
        LocalDateTime start;
        LocalDateTime end;
        String label;
        switch (key) {
            case "7d":
                start = today.minusDays(6).atStartOfDay();
                end = LocalDateTime.now();
                label = "近七天";
                break;
            case "month":
                start = today.withDayOfMonth(1).atStartOfDay();
                end = LocalDateTime.now();
                label = "这个月";
                break;
            case "lastMonth":
                start = today.withDayOfMonth(1).minusMonths(1).atStartOfDay();
                end = today.withDayOfMonth(1).atStartOfDay();
                label = "上个月";
                break;
            case "year":
                start = today.withDayOfYear(1).atStartOfDay();
                end = LocalDateTime.now();
                label = "今年";
                break;
            case "lastYear":
                start = today.withDayOfYear(1).minusYears(1).atStartOfDay();
                end = today.withDayOfYear(1).atStartOfDay();
                label = "去年";
                break;
            case "today":
            default:
                start = today.atStartOfDay();
                end = LocalDateTime.now();
                label = "今天";
                break;
        }

        // 今年/去年按月分桶，其余按天分桶
        boolean monthly = "year".equals(key) || "lastYear".equals(key);
        String pattern = monthly ? MONTH_PATTERN : DAY_PATTERN;

        Date startDate = Date.from(start.atZone(ZoneId.systemDefault()).toInstant());
        Date endDate = Date.from(end.atZone(ZoneId.systemDefault()).toInstant());

        List<String> labels = buildLabels(start, end, monthly);
        Map<String, Long> memberMap = toCountMap(mallStatMapper.countMembersByLabel(startDate, endDate, pattern));
        Map<String, Long> merchantMap = toCountMap(mallStatMapper.countMerchantsByLabel(startDate, endDate, pattern));

        List<Long> memberSeries = new ArrayList<>(labels.size());
        List<Long> merchantSeries = new ArrayList<>(labels.size());
        for (String bucket : labels) {
            memberSeries.add(memberMap.getOrDefault(bucket, 0L));
            merchantSeries.add(merchantMap.getOrDefault(bucket, 0L));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("range", key);
        result.put("rangeLabel", label);
        result.put("startTime", startDate);
        result.put("endTime", endDate);
        result.put("granularity", monthly ? "month" : "day");
        // 总量（卡片）
        result.put("memberTotal", mallStatMapper.countMembers());
        result.put("merchantTotal", mallStatMapper.countMerchants());
        // 区间新增（卡片副标题）
        result.put("newMemberCount", mallStatMapper.countMembersBetween(startDate, endDate));
        result.put("newMerchantCount", mallStatMapper.countMerchantsBetween(startDate, endDate));
        // 趋势（柱状图）
        result.put("labels", labels);
        result.put("memberSeries", memberSeries);
        result.put("merchantSeries", merchantSeries);
        return result;
    }

    /**
     * 生成分桶标签（含空的桶：没数据的日期也要占一根柱子，否则 x 轴会跳日期）
     */
    private List<String> buildLabels(LocalDateTime start, LocalDateTime end, boolean monthly) {
        List<String> labels = new ArrayList<>();
        if (start == null || end == null || !end.isAfter(start)) {
            return labels;
        }
        // end 是开区间，减 1 纳秒拿到"最后一个被包含的时刻"所在日期/月份
        LocalDate lastIncluded = end.minusNanos(1).toLocalDate();
        LocalDate cursor = monthly ? start.toLocalDate().withDayOfMonth(1) : start.toLocalDate();
        DateTimeFormatter formatter = monthly ? MONTH_FORMAT : DAY_FORMAT;
        while (!cursor.isAfter(lastIncluded)) {
            labels.add(cursor.format(formatter));
            cursor = monthly ? cursor.plusMonths(1) : cursor.plusDays(1);
        }
        return labels;
    }

    /** 把 [{label, cnt}] 转成 label -> count，数字类型由 JDBC 决定，统一按 Number 取 */
    private Map<String, Long> toCountMap(List<Map<String, Object>> rows) {
        Map<String, Long> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Object label = row.get("label");
            Object count = row.get("cnt");
            if (label == null) {
                continue;
            }
            map.put(String.valueOf(label), count == null ? 0L : ((Number) count).longValue());
        }
        return map;
    }
}
