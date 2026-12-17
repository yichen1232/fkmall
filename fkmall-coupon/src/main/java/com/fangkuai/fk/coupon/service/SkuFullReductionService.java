package com.fangkuai.fk.coupon.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.to.SkuReductionTo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.coupon.entity.SkuFullReductionEntity;

import java.util.Map;

/**
 * 商品满减信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
public interface SkuFullReductionService extends IService<SkuFullReductionEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void saveSkuReduction(SkuReductionTo skuReductionTo);
}

