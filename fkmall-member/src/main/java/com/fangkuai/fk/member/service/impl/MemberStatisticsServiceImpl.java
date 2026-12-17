package com.fangkuai.fk.member.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fangkuai.fk.member.dao.MemberDao;
import com.fangkuai.fk.member.dao.MemberStatisticsInfoDao;
import com.fangkuai.fk.member.entity.MemberEntity;
import com.fangkuai.fk.member.entity.MemberStatisticsInfoEntity;
import com.fangkuai.fk.member.service.MemberStatisticsService;

/**
 * 会员统计实现
 *
 * <p>全部走 COUNT / SUM 聚合，不要把整表查出来在内存里算 ——
 * 会员量大起来之后那种写法会直接把服务打挂。
 *
 * @author fk
 */
@Service
public class MemberStatisticsServiceImpl implements MemberStatisticsService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private MemberDao memberDao;

    @Autowired
    private MemberStatisticsInfoDao statisticsInfoDao;

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();

        // 会员总数 + 近 7 天新增
        result.put("totalMembers", memberDao.selectCount(null));
        result.put("newMembers7d", memberDao.selectCount(new QueryWrapper<MemberEntity>()
                .ge("create_time", LocalDate.now().minusDays(6).atStartOfDay())));

        // 会员积分总额（NULL 也要算成 0，别让前端显示 null）
        List<Map<String, Object>> memberSum = memberDao.selectMaps(new QueryWrapper<MemberEntity>()
                .select("IFNULL(SUM(integration), 0) AS totalIntegration"));
        result.put("totalIntegration", number(memberSum, "totalIntegration"));

        // 订单数 / 消费额 / 领券数 / 评价数：来自会员统计汇总表
        List<Map<String, Object>> statSum = statisticsInfoDao.selectMaps(new QueryWrapper<MemberStatisticsInfoEntity>()
                .select("IFNULL(SUM(order_count), 0)       AS totalOrders",
                        "IFNULL(SUM(consume_amount), 0)    AS totalConsume",
                        "IFNULL(SUM(coupon_count), 0)      AS totalCoupons",
                        "IFNULL(SUM(comment_count), 0)     AS totalComments",
                        "IFNULL(SUM(return_order_count),0) AS totalReturns"));
        result.put("totalOrders", number(statSum, "totalOrders"));
        result.put("totalConsume", number(statSum, "totalConsume"));
        result.put("totalCoupons", number(statSum, "totalCoupons"));
        result.put("totalComments", number(statSum, "totalComments"));
        result.put("totalReturns", number(statSum, "totalReturns"));

        // 日均消费：消费总额 / 有订单的会员数没意义，这里给"客单价"更有用
        BigDecimal consume = new BigDecimal(String.valueOf(result.get("totalConsume")));
        BigDecimal orders = new BigDecimal(String.valueOf(result.get("totalOrders")));
        result.put("avgOrderAmount", orders.compareTo(BigDecimal.ZERO) > 0
                ? consume.divide(orders, 2, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO);

        return result;
    }

    @Override
    public List<Map<String, Object>> trend(int days) {
        int span = days <= 0 ? 7 : Math.min(days, 90);
        LocalDate start = LocalDate.now().minusDays(span - 1L);

        // 一次 group by 拿到有数据的日期，再在内存里补齐没有数据的日期
        List<Map<String, Object>> rows = memberDao.selectMaps(new QueryWrapper<MemberEntity>()
                .select("DATE_FORMAT(create_time, '%Y-%m-%d') AS d", "COUNT(*) AS c")
                .ge("create_time", start.atStartOfDay())
                .groupBy("DATE_FORMAT(create_time, '%Y-%m-%d')"));

        Map<String, Object> countByDay = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            countByDay.put(String.valueOf(row.get("d")), row.get("c"));
        }

        List<Map<String, Object>> result = new ArrayList<>(span);
        for (int i = 0; i < span; i++) {
            String day = start.plusDays(i).format(DAY);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day);
            // 没数据的日期补 0，否则前端画折线会断
            item.put("count", countByDay.getOrDefault(day, 0L));
            result.add(item);
        }

        return result;
    }

    /** 聚合查询返回的是单行 Map，取不到就按 0 处理 */
    private Object number(List<Map<String, Object>> rows, String key) {
        if (rows == null || rows.isEmpty()) {
            return BigDecimal.ZERO;
        }
        Object value = rows.get(0).get(key);

        return value == null ? BigDecimal.ZERO : value;
    }
}
