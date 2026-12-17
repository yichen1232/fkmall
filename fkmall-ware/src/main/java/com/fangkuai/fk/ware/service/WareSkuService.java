package com.fangkuai.fk.ware.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.to.OrderTo;
import com.fangkuai.common.to.mq.StockLockedTo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.ware.entity.WareSkuEntity;
import com.fangkuai.common.to.SkuHasStockVo;
import com.fangkuai.fk.ware.vo.WareSkuLockVo;

import java.util.List;
import java.util.Map;

/**
 * 商品库存
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 16:03:46
 */
public interface WareSkuService extends IService<WareSkuEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void addStock(Long skuId, Long wareId, Integer skuNum);

    List<SkuHasStockVo> getSkuHasStock(List<Long> skuId);

    Boolean orderLockStock(WareSkuLockVo vo);


    void unlockStock(StockLockedTo to);

    void unlockStock(OrderTo orderTo);
}

