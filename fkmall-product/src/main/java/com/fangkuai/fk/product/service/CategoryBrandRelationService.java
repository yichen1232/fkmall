package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.valid.AddGroup;
import com.fangkuai.common.valid.UpdateGroup;
import com.fangkuai.fk.product.entity.BrandEntity;
import com.fangkuai.fk.product.entity.CategoryBrandRelationEntity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import java.util.List;
import java.util.Map;

/**
 * 品牌分类关联
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface CategoryBrandRelationService extends IService<CategoryBrandRelationEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void saveDetail(CategoryBrandRelationEntity categoryBrandRelation);

    void updateBrand(@NotNull(message = "修改必须指定品牌id",groups = {UpdateGroup.class}) @Null(message = "新增不能指定id",groups = {AddGroup.class}) Long brandId, @NotBlank(message = "品牌名必须提交",groups = {AddGroup.class,UpdateGroup.class}) String name);

    void updateCascade(Long catId, String name);

    List<BrandEntity> getBrandsByCatId(Long catId);
}

