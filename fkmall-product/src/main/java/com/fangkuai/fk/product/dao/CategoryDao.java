package com.fangkuai.fk.product.dao;

import com.fangkuai.fk.product.entity.CategoryEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品三级分类
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@Mapper
public interface CategoryDao extends BaseMapper<CategoryEntity> {
	
}
