package com.fangkuai.fk.coupon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import com.fangkuai.fk.coupon.service.CouponHistoryService;
import com.fangkuai.fk.coupon.vo.MyCouponVo;


/**
 * 优惠券发放（领取）记录
 *
 * <p>这张表是账目，写入方只有 C 端领券接口（CouponServiceImpl#receive），后台只读。
 * 领券那侧必须「扣发行量 receive_count + 写明细」放在同一个事务里，
 * 只做一边，统计和券列表就永远对不上。
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
@Service("couponHistoryService")
public class CouponHistoryServiceImpl extends ServiceImpl<CouponHistoryDao, CouponHistoryEntity> implements CouponHistoryService {

    @Autowired
    private CouponDao couponDao;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        LambdaQueryWrapper<CouponHistoryEntity> lambdaQueryWrapper = new LambdaQueryWrapper<>();

        // key：昵称模糊 + 订单号精确。order_sn 是 bigint，只有纯数字才拼 eq（否则隐式转换会匹配错、走不了索引）
        String key = str(params.get("key"));
        if (StringUtils.isNotBlank(key)) {
            boolean numeric = StringUtils.isNumeric(key);
            lambdaQueryWrapper.and(w -> w.like(CouponHistoryEntity::getMemberNickName, key)
                    .or(numeric, i -> i.eq(CouponHistoryEntity::getOrderSn, Long.valueOf(key))));
        }

        // 注意：前端下拉没选时可能传空串，不能用 != null 判 —— MySQL 里 0 = '' 为真，
        // 传 useType='' 会被当成"筛 use_type = 0"，静默只查出未使用的那批
        String couponId = str(params.get("couponId"));
        if (StringUtils.isNotBlank(couponId)) {
            lambdaQueryWrapper.eq(CouponHistoryEntity::getCouponId, Long.valueOf(couponId));
        }
        String memberId = str(params.get("memberId"));
        if (StringUtils.isNotBlank(memberId)) {
            lambdaQueryWrapper.eq(CouponHistoryEntity::getMemberId, Long.valueOf(memberId));
        }
        String getType = str(params.get("getType"));
        if (StringUtils.isNotBlank(getType)) {
            lambdaQueryWrapper.eq(CouponHistoryEntity::getGetType, Integer.valueOf(getType));
        }
        String useType = str(params.get("useType"));
        if (StringUtils.isNotBlank(useType)) {
            lambdaQueryWrapper.eq(CouponHistoryEntity::getUseType, Integer.valueOf(useType));
        }
        String startTime = str(params.get("startTime"));
        if (StringUtils.isNotBlank(startTime)) {
            lambdaQueryWrapper.ge(CouponHistoryEntity::getCreateTime, startTime);
        }
        String endTime = str(params.get("endTime"));
        if (StringUtils.isNotBlank(endTime)) {
            lambdaQueryWrapper.le(CouponHistoryEntity::getCreateTime, endTime);
        }

        // 必须给默认排序：MySQL 不保证无 ORDER BY 的返回顺序，翻页会重复行/漏行
        lambdaQueryWrapper.orderByDesc(CouponHistoryEntity::getCreateTime)
                .orderByDesc(CouponHistoryEntity::getId);

        IPage<CouponHistoryEntity> page = this.page(
                new Query<CouponHistoryEntity>().getPage(params),
                lambdaQueryWrapper
        );

        return new PageUtils(page);
    }

    @Override
    public Map<String, Long> statistics(Long couponId) {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("received", 0L);
        result.put("unused", 0L);
        result.put("used", 0L);
        result.put("expired", 0L);

        // 必须用 QueryWrapper（字符串 select）才能写出 count(*) as cnt：
        // LambdaQueryWrapper.select(SFunction...) 只能选实体字段，选不出聚合列
        List<Map<String, Object>> rows = baseMapper.selectMaps(
                new QueryWrapper<CouponHistoryEntity>()
                        .select("use_type", "count(*) as cnt")
                        .eq("coupon_id", couponId)
                        .groupBy("use_type"));

        long received = 0L;
        for (Map<String, Object> row : rows) {
            long cnt = ((Number) row.get("cnt")).longValue();
            received += cnt;
            Object useType = row.get("use_type");
            if (useType == null) {
                // 历史脏数据：只计入发放总数，不归属到任何状态
                continue;
            }
            int type = ((Number) useType).intValue();
            if (type == 1) {
                result.merge("used", cnt, Long::sum);
            } else if (type == 2) {
                result.merge("expired", cnt, Long::sum);
            } else {
                result.merge("unused", cnt, Long::sum);
            }
        }
        result.put("received", received);

        return result;
    }

    /** params 里的值取成去空格的字符串，null 安全 */
    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    /**
     * C 端「我的优惠券」
     *
     * <p>明细在 sms_coupon_history，券面在 sms_coupon —— 两次查询后在内存里拼，
     * 不写 join SQL：券只有几张，IN 查询比联表更好维护，也不用再开 XML。
     */
    @Override
    public List<MyCouponVo> listMine(Long memberId) {
        List<CouponHistoryEntity> histories = this.list(new LambdaQueryWrapper<CouponHistoryEntity>()
                .eq(CouponHistoryEntity::getMemberId, memberId)
                .orderByDesc(CouponHistoryEntity::getCreateTime)
                .orderByDesc(CouponHistoryEntity::getId));
        if (histories.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> couponIds = histories.stream()
                .map(CouponHistoryEntity::getCouponId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, CouponEntity> couponMap = couponIds.isEmpty()
                ? Collections.emptyMap()
                : couponDao.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(CouponEntity::getId, c -> c));

        List<MyCouponVo> list = new ArrayList<>(histories.size());
        for (CouponHistoryEntity history : histories) {
            CouponEntity coupon = couponMap.get(history.getCouponId());
            MyCouponVo vo = new MyCouponVo();
            vo.setHistoryId(history.getId());
            vo.setCouponId(history.getCouponId());
            vo.setGetType(history.getGetType());
            vo.setUseType(history.getUseType());
            vo.setCreateTime(history.getCreateTime());
            vo.setUseTime(history.getUseTime());
            if (coupon != null) {
                vo.setCouponName(coupon.getCouponName());
                vo.setCouponImg(coupon.getCouponImg());
                vo.setAmount(coupon.getAmount());
                vo.setMinPoint(coupon.getMinPoint());
                vo.setStartTime(coupon.getStartTime());
                vo.setEndTime(coupon.getEndTime());
                vo.setMemberLevel(coupon.getMemberLevel());
            }
            list.add(vo);
        }

        return list;
    }

}
