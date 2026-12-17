package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.product.entity.BrandEntity;

import java.util.Map;

/**
 * 品牌
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface BrandService extends IService<BrandEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void updateDetail(BrandEntity brand);
}

