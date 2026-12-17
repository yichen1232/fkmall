package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.product.entity.SpuInfoDescEntity;
import com.fangkuai.fk.product.entity.SpuInfoEntity;
import com.fangkuai.fk.product.vo.SpuSaveVo;

import java.util.List;
import java.util.Map;

/**
 * spu信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface SpuInfoService extends IService<SpuInfoEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void saveSpuInfo(SpuSaveVo vo);


    PageUtils queryPageByCibdition(Map<String, Object> params);

    void up(Long spuId);

    SpuInfoEntity getSpuInfoBySkuID(Long skuId);

    /**
     * 设置商品是否包邮（商品管理列表里的开关）
     *
     * <p>只更新 free_shipping 一列：整实体更新会把没传的字段刷成 null。
     *
     * @param spuId        商品 id
     * @param freeShipping 1 包邮 / 0 不包邮
     */
    void updateFreeShipping(Long spuId, Integer freeShipping);

    /**
     * 按 SKU 批量查包邮状态
     *
     * <p>给下单用：一个订单里的商品全部包邮，这单运费才由商家承担。
     *
     * @param skuIds SKU id 列表
     * @return skuId -> 1 包邮 / 0 不包邮（查不到的 SKU 也补 0）
     */
    Map<Long, Integer> getSkuFreeShipping(List<Long> skuIds);

    /**
     * 按 SPU 批量查包邮状态
     *
     * @param spuIds SPU id 列表
     * @return spuId -> 1 包邮 / 0 不包邮（查不到的 SPU 不返回，前端按 0 处理）
     */
    Map<Long, Integer> getSpuFreeShipping(List<Long> spuIds);
}

