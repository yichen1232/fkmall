package com.fangkuai.fk.coupon.service.impl;

import com.fangkuai.common.to.MemberPrice;
import com.fangkuai.common.to.SkuReductionTo;
import com.fangkuai.fk.coupon.entity.MemberPriceEntity;
import com.fangkuai.fk.coupon.entity.SkuLadderEntity;
import com.fangkuai.fk.coupon.service.MemberPriceService;
import com.fangkuai.fk.coupon.service.SkuLadderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.coupon.dao.SkuFullReductionDao;
import com.fangkuai.fk.coupon.entity.SkuFullReductionEntity;
import com.fangkuai.fk.coupon.service.SkuFullReductionService;


@Service("skuFullReductionService")
@RequiredArgsConstructor
public class SkuFullReductionServiceImpl extends ServiceImpl<SkuFullReductionDao, SkuFullReductionEntity> implements SkuFullReductionService {

    private final SkuLadderService skuLadderService;
    private final MemberPriceService memberPriceService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<SkuFullReductionEntity> page = this.page(
                new Query<SkuFullReductionEntity>().getPage(params),
                new QueryWrapper<SkuFullReductionEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public void saveSkuReduction(SkuReductionTo skuReductionTo) {
        SkuLadderEntity skuLadderEntity = new SkuLadderEntity();
        skuLadderEntity.setSkuId(skuReductionTo.getSkuId());
        skuLadderEntity.setFullCount(skuReductionTo.getFullCount());
        skuLadderEntity.setDiscount(skuReductionTo.getDiscount());
        skuLadderEntity.setAddOther(skuReductionTo.getCountStatus());
        /*
         * 【判断条件是 fullCount > 0，不是 priceStatus > 0】
         * fullCount 是"满几件"，priceStatus 是"是否叠加其他优惠"的开关（0/1）。
         * 原来拿 priceStatus 当触发条件：只配了阶梯价、没勾"叠加其他优惠"的商品，
         * priceStatus=0 -> 阶梯价整条不落库，商品详情/下单都看不到阶梯优惠。
         */
        if (skuReductionTo.getFullCount() > 0) {
            skuLadderService.saveOrUpdate(skuLadderEntity);
        }

        SkuFullReductionEntity reductionEntity = new SkuFullReductionEntity();
        BeanUtils.copyProperties(skuReductionTo, reductionEntity);
        if (reductionEntity.getFullPrice() != null
                && reductionEntity.getFullPrice().compareTo(new BigDecimal("0")) == 1){
            this.saveOrUpdate(reductionEntity);
        }


        List<MemberPrice> memberPricet = skuReductionTo.getMemberPrice();
        // 只配了满减/阶梯、没配会员价时这个 list 是 null，不判空下面 stream 直接 NPE
        if (memberPricet == null || memberPricet.isEmpty()) {
            return;
        }
        List<MemberPriceEntity> collect = memberPricet.stream().map(item -> {
            MemberPriceEntity memberPriceEntity = new MemberPriceEntity();
            memberPriceEntity.setSkuId(skuReductionTo.getSkuId());
            /*
             * 【漏了这一行】sms_member_price 是按会员等级取价的：
             * member_level_id 不写就是 NULL，前端/下单按等级一查全是空。
             * MemberPrice.id 传的就是会员等级 id（对应 memberLevelName）。
             */
            memberPriceEntity.setMemberLevelId(item.getId());
            memberPriceEntity.setMemberLevelName(item.getName());
            memberPriceEntity.setMemberPrice(item.getPrice());
            memberPriceEntity.setAddOther(1);
            return memberPriceEntity;
        }).filter(item -> item.getMemberPrice() != null
                        && item.getMemberPrice().compareTo(new BigDecimal("0")) == 1)
                .collect(Collectors.toList());
        memberPriceService.saveBatch(collect);

    }
}