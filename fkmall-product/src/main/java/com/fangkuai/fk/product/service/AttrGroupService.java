package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.product.entity.AttrGroupEntity;
import com.fangkuai.fk.product.vo.AttrGroupWithAttrsVo;
import com.fangkuai.fk.product.vo.SpuItemAttrGroupVo;

import java.util.List;
import java.util.Map;

/**
 * 属性分组
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface AttrGroupService extends IService<AttrGroupEntity> {

    PageUtils queryPage(Map<String, Object> params);

    PageUtils queryPage(Map<String, Object> params, Long catelogId);

    List<AttrGroupWithAttrsVo> getAttrGroupWithAttrsByCatelogId(Long catelogId);

    List<SpuItemAttrGroupVo> getAttrGroupWithAttrsBySpuId(Long spuId, Long catalogId);

}

