package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.product.entity.SkuInfoEntity;
import com.fangkuai.fk.product.vo.SkuItemVo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * sku信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface SkuInfoService extends IService<SkuInfoEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void setSkuInfo(SkuInfoEntity skuInfoEntity);

    PageUtils queryPageByCondition(Map<String, Object> params);

    List<SkuInfoEntity> getSkusBySpuId(Long spuId);

    SkuItemVo item(Long skuId) throws ExecutionException, InterruptedException;

    /**
     * 设置单个 SKU 是否包邮
     *
     * @param skuId        SKU id
     * @param freeShipping 1 包邮 / 0 不包邮
     */
    void updateFreeShipping(Long skuId, Integer freeShipping);
}

