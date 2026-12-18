package com.fangkuai.fk.coupon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fangkuai.fk.coupon.entity.SeckillSkuRelationEntity;
import com.fangkuai.fk.coupon.service.SeckillSkuRelationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.coupon.dao.SeckillSessionDao;
import com.fangkuai.fk.coupon.entity.SeckillSessionEntity;
import com.fangkuai.fk.coupon.service.SeckillSessionService;


@Service("seckillSessionService")
@RequiredArgsConstructor
public class SeckillSessionServiceImpl extends ServiceImpl<SeckillSessionDao, SeckillSessionEntity> implements SeckillSessionService {

    private final SeckillSkuRelationService seckillSkuRelationService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<SeckillSessionEntity> page = this.page(
                new Query<SeckillSessionEntity>().getPage(params),
                new QueryWrapper<SeckillSessionEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public List<SeckillSessionEntity> getLate3DaySesson() {
        /*
         * 后台的秒杀场次是「每日场次」（name 是 8:00 / 20:00 这样的时辰，页面叫「每日开始时间」），
         * start_time / end_time 里的日期只是当初建数据时留下的，会过期。
         *
         * 旧实现按 [今天00:00, 后天23:59] 过滤库里的 start_time：只要数据是哪天前建的
         * （比如演示库停在 2026-12-14，今天是 12-18），就永远查不到任何场次 →
         * 秒杀服务预热不到东西 → C 端页面一直显示「当前没有秒杀场次」。
         *
         * 现在把每一行当成「每日重复的模板」，按当前时间算出它的下一次场次：
         *   - 今天这场还没结束（进行中 / 即将开始）→ 用今天；
         *   - 今天这场已经结束 → 顺延到明天同一时刻，跨天场次（22:00~次日00:00）保持原时长。
         * 这样无论库里日期停在哪天，预热出来的永远是「今天剩余场次 + 明天前半天的场次」，
         * 不再需要人工去后台把场次日期一天天改成今天。
         */
        List<SeckillSessionEntity> templates = this.list(new LambdaQueryWrapper<SeckillSessionEntity>()
                .eq(SeckillSessionEntity::getStatus, 1)
                .orderByAsc(SeckillSessionEntity::getStartTime));
        if (templates == null || templates.isEmpty()) {
            return new ArrayList<>();
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        List<SeckillSessionEntity> result = new ArrayList<>();

        for (SeckillSessionEntity template : templates) {
            if (template.getStartTime() == null) {
                continue;
            }
            LocalDateTime srcStart = LocalDateTime.ofInstant(template.getStartTime().toInstant(), ZoneId.systemDefault());
            LocalDateTime srcEnd = template.getEndTime() == null
                    ? srcStart.plusHours(1)
                    : LocalDateTime.ofInstant(template.getEndTime().toInstant(), ZoneId.systemDefault());

            // 场次时长：结束时间存在次日（22:00~次日 00:00）；脏数据里 end<=start 时也按跨天算
            Duration duration = Duration.between(srcStart, srcEnd);
            if (duration.isZero() || duration.isNegative()) {
                duration = duration.plusDays(1);
            }

            LocalDateTime start = LocalDateTime.of(today, srcStart.toLocalTime());
            LocalDateTime end = start.plus(duration);
            if (!now.isBefore(end)) {
                // 今天这一场已经结束，取明天同一时刻
                start = start.plusDays(1);
                end = end.plusDays(1);
            }

            SeckillSessionEntity session = new SeckillSessionEntity();
            BeanUtils.copyProperties(template, session);
            session.setStartTime(Date.from(start.atZone(ZoneId.systemDefault()).toInstant()));
            session.setEndTime(Date.from(end.atZone(ZoneId.systemDefault()).toInstant()));

            // 这里是按「场次 id」查关联商品，不是按 skuId：
            // 写成 getSkuId 等于拿场次 id 去匹配 sku_id，永远查不到，秒杀预热出来的每个场次都是空商品
            List<SeckillSkuRelationEntity> relationEntities = seckillSkuRelationService.list(
                    new LambdaQueryWrapper<SeckillSkuRelationEntity>()
                            .eq(SeckillSkuRelationEntity::getPromotionSessionId, template.getId()));
            session.setRelationSkus(relationEntities);
            result.add(session);
        }

        result.sort(Comparator.comparing(SeckillSessionEntity::getStartTime));
        return result;
    }
}