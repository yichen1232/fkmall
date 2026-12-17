package com.fangkuai.fk.coupon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.coupon.dao.CouponDao;
import com.fangkuai.fk.coupon.dao.CouponHistoryDao;
import com.fangkuai.fk.coupon.entity.CouponEntity;
import com.fangkuai.fk.coupon.entity.CouponHistoryEntity;
import com.fangkuai.fk.coupon.service.CouponService;
import com.fangkuai.fk.coupon.vo.CouponCenterVo;


@Service("couponService")
public class CouponServiceImpl extends ServiceImpl<CouponDao, CouponEntity> implements CouponService {

    @Autowired
    private CouponHistoryDao couponHistoryDao;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<CouponEntity> page = this.page(
                new Query<CouponEntity>().getPage(params),
                new QueryWrapper<CouponEntity>()
        );

        return new PageUtils(page);
    }

    /**
     * 发布 / 下架
     *
     * <p>publish 三态：0 待发布 / 1 已发布 / 2 已下架（"已过期"由时间算，不落库）。
     * 校验只对"发布"做：下架任何时候都该放行，不能被时间挡住。
     *
     * <p>到点自动发布还没实现：定时任务把 publish=0 且已进入领取窗口的券置 1 即可，
     * 条件必须是 publish=0，否则会把手动下架的 2 又翻回来。
     */
    @Override
    public void publish(Long id, Integer publish) {
        if (publish == null || (publish != 1 && publish != 2)) {
            throw new IllegalArgumentException("publish 只能是 1(发布) 或 2(下架)");
        }
        CouponEntity coupon = this.getById(id);
        if (coupon == null) {
            throw new IllegalArgumentException("优惠券不存在：" + id);
        }

        if (publish == 1) {
            Date start = coupon.getEnableStartTime();
            Date end = coupon.getEnableEndTime();
            if (start == null || end == null) {
                throw new IllegalArgumentException("请先设置领取开始/结束日期");
            }
            if (!end.after(start)) {
                throw new IllegalArgumentException("领取结束日期必须晚于开始日期");
            }
            if (!end.after(new Date())) {
                throw new IllegalArgumentException("该券已过期，请先修改领取结束日期再发布");
            }
            if (coupon.getPublishCount() == null || coupon.getPublishCount() <= 0) {
                throw new IllegalArgumentException("发行总量必须大于 0");
            }
            if (coupon.getAmount() != null && coupon.getMinPoint() != null
                    && coupon.getAmount().compareTo(coupon.getMinPoint()) > 0) {
                throw new IllegalArgumentException("金额不能大于使用门槛");
            }
        }

        // 只 set publish 一列：updateById(整实体) 在并发下会把别人刚改的字段覆盖回去
        boolean updated = this.update(new LambdaUpdateWrapper<CouponEntity>()
                .eq(CouponEntity::getId, id)
                .set(CouponEntity::getPublish, publish));
        if (!updated) {
            throw new IllegalArgumentException("发布状态更新失败，请重试");
        }
    }

    /**
     * 到领取开始时间自动发布（由 xxl-job 的 couponAutoPublishJobHandler 每分钟触发）
     *
     * <p>只在 publish=0 上做文章：2 是手动下架，故意不动它。
     * 用 baseMapper.update 而不是 this.update，是为了拿到影响行数写进执行日志。
     */
    @Override
    public int autoPublish() {
        Date now = new Date();
        return this.baseMapper.update(null, new LambdaUpdateWrapper<CouponEntity>()
                .eq(CouponEntity::getPublish, 0)
                .le(CouponEntity::getEnableStartTime, now)
                .gt(CouponEntity::getEnableEndTime, now)
                .set(CouponEntity::getPublish, 1));
    }

    /**
     * C 端领券
     *
     * <p>并发模型：先对券行加排他锁（FOR UPDATE），同一张券的领取请求在这里排队，
     * 后面的校验和写明细都是串行的，不需要分布式锁，也不用 Redis 预扣。
     *
     * <p>锁完为什么还要条件 UPDATE 扣量：锁能挡住同一张券的并发，
     * 而 {@code receive_count < publish_count} 是最终防线 —— 以后就算把锁换掉，也不会超发。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long couponId, Long memberId, String memberNickName) {
        if (couponId == null || memberId == null) {
            throw new IllegalArgumentException("参数不完整");
        }

        // ① 当前读 + 行锁。这一步不建快照，第 ④ 步的 count 才看得见前一个事务刚插入的明细
        //    （InnoDB 的 read view 是"第一次普通读"时建立的，不是事务开始时）
        CouponEntity coupon = this.baseMapper.selectByIdForUpdate(couponId);
        if (coupon == null) {
            throw new IllegalArgumentException("优惠券不存在");
        }

        // ② 发布状态 + 领取时间窗
        if (!Integer.valueOf(1).equals(coupon.getPublish())) {
            throw new IllegalArgumentException("该券未发布，不能领取");
        }
        Date now = new Date();
        if (coupon.getEnableStartTime() == null || coupon.getEnableEndTime() == null) {
            throw new IllegalArgumentException("该券没有设置领取时间");
        }
        if (now.before(coupon.getEnableStartTime())) {
            throw new IllegalArgumentException("还没到领取时间");
        }
        if (now.after(coupon.getEnableEndTime())) {
            throw new IllegalArgumentException("该券已过期");
        }

        // ③ 发行量
        int publishCount = coupon.getPublishCount() == null ? 0 : coupon.getPublishCount();
        int receiveCount = coupon.getReceiveCount() == null ? 0 : coupon.getReceiveCount();
        if (receiveCount >= publishCount) {
            throw new IllegalArgumentException("券已领完");
        }

        // ④ 每人限领：数明细，不数计数器。
        //    这里不按 use_type 过滤 —— 过期/用掉的也算领过，否则能靠"等它过期"无限领
        int perLimit = coupon.getPerLimit() == null || coupon.getPerLimit() <= 0 ? 1 : coupon.getPerLimit();
        Long mine = couponHistoryDao.selectCount(new LambdaQueryWrapper<CouponHistoryEntity>()
                .eq(CouponHistoryEntity::getCouponId, couponId)
                .eq(CouponHistoryEntity::getMemberId, memberId));
        long received = mine == null ? 0L : mine;
        if (received >= perLimit) {
            throw new IllegalArgumentException("每人限领 " + perLimit + " 张，你已领 " + received + " 张");
        }

        // ⑤ 扣发行量：条件更新，影响 0 行说明被别人抢完
        int rows = this.baseMapper.increaseReceiveCount(couponId);
        if (rows == 0) {
            throw new IllegalArgumentException("券已领完");
        }

        // ⑥ 写明细：和 ⑤ 同一事务，任何一步失败一起回滚，不会"扣了量却没记录"
        CouponHistoryEntity history = new CouponHistoryEntity();
        history.setCouponId(couponId);
        history.setMemberId(memberId);
        history.setMemberNickName(StringUtils.isNotBlank(memberNickName) ? memberNickName : "会员" + memberId);
        history.setGetType(1);      // 1 = 主动领取
        history.setCreateTime(now);
        history.setUseType(0);      // 0 = 未使用
        couponHistoryDao.insert(history);
    }

    /**
     * 领券中心（C 端）
     *
     * <p>只筛"还没结束领取"的券；库存/限领都不在 SQL 里过滤，
     * 因为已抢光的卡片也要显示（京东那样灰掉按钮），否则运营看不到效果。
     */
    @Override
    public PageUtils listCenter(Map<String, Object> params, Long memberId) {
        Date now = new Date();

        LambdaQueryWrapper<CouponEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CouponEntity::getPublish, 1)
                .isNotNull(CouponEntity::getEnableStartTime)
                .isNotNull(CouponEntity::getEnableEndTime)
                .gt(CouponEntity::getEnableEndTime, now);

        String couponType = params.get("couponType") == null ? null : String.valueOf(params.get("couponType")).trim();
        if (StringUtils.isNotBlank(couponType)) {
            wrapper.eq(CouponEntity::getCouponType, Integer.valueOf(couponType));
        }
        // 面额大的靠前，其次新券靠前（课程项目不需要更复杂的排序）
        wrapper.orderByDesc(CouponEntity::getAmount).orderByDesc(CouponEntity::getId);

        IPage<CouponEntity> page = this.page(new Query<CouponEntity>().getPage(params), wrapper);
        List<CouponEntity> records = page.getRecords();
        if (records.isEmpty()) {
            return new PageUtils(new ArrayList<CouponCenterVo>(), 0, (int) page.getSize(), (int) page.getCurrent());
        }

        // 一次查出"我在这批券上各领了几张"，避免每张券查一次库
        Map<Long, Long> mineMap = new HashMap<>();
        if (memberId != null) {
            List<Long> couponIds = records.stream().map(CouponEntity::getId).collect(Collectors.toList());
            List<Map<String, Object>> rows = couponHistoryDao.selectMaps(new QueryWrapper<CouponHistoryEntity>()
                    .select("coupon_id", "count(*) as cnt")
                    .eq("member_id", memberId)
                    .in("coupon_id", couponIds)
                    .groupBy("coupon_id"));
            for (Map<String, Object> row : rows) {
                mineMap.put(((Number) row.get("coupon_id")).longValue(), ((Number) row.get("cnt")).longValue());
            }
        }

        List<CouponCenterVo> list = new ArrayList<>(records.size());
        for (CouponEntity coupon : records) {
            list.add(toCenterVo(coupon, mineMap.getOrDefault(coupon.getId(), 0L), now));
        }

        return new PageUtils(list, (int) page.getTotal(), (int) page.getSize(), (int) page.getCurrent());
    }

    /** 券 + 本人已领张数 → 卡片（剩余量、按钮状态都在这里算） */
    private CouponCenterVo toCenterVo(CouponEntity coupon, long myReceived, Date now) {
        int publishCount = coupon.getPublishCount() == null ? 0 : coupon.getPublishCount();
        int receiveCount = coupon.getReceiveCount() == null ? 0 : coupon.getReceiveCount();
        int remain = Math.max(0, publishCount - receiveCount);
        // 和领取接口保持同一口径：perLimit 为 0/NULL 视为限领 1 张
        int perLimit = coupon.getPerLimit() == null || coupon.getPerLimit() <= 0 ? 1 : coupon.getPerLimit();

        CouponCenterVo vo = new CouponCenterVo();
        vo.setCouponId(coupon.getId());
        vo.setCouponName(coupon.getCouponName());
        vo.setCouponImg(coupon.getCouponImg());
        vo.setCouponType(coupon.getCouponType());
        vo.setAmount(coupon.getAmount());
        vo.setMinPoint(coupon.getMinPoint());
        vo.setPerLimit(perLimit);
        vo.setPublishCount(publishCount);
        vo.setReceiveCount(receiveCount);
        vo.setRemainCount(remain);
        vo.setMyReceived((int) myReceived);
        vo.setMemberLevel(coupon.getMemberLevel());
        vo.setEnableStartTime(coupon.getEnableStartTime());
        vo.setEnableEndTime(coupon.getEnableEndTime());
        vo.setStartTime(coupon.getStartTime());
        vo.setEndTime(coupon.getEndTime());

        if (coupon.getEnableStartTime().after(now)) {
            vo.setStatus(1);
            vo.setStatusText("未开始");
        } else if (remain <= 0) {
            vo.setStatus(2);
            vo.setStatusText("已抢光");
        } else if (myReceived >= perLimit) {
            vo.setStatus(3);
            vo.setStatusText("已领取");
        } else {
            vo.setStatus(0);
            vo.setStatusText("立即领取");
        }

        return vo;
    }
}
