package com.fangkuai.fk.product.dao;

import com.fangkuai.fk.product.entity.CommentReplayEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品评价回复关系
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@Mapper
public interface CommentReplayDao extends BaseMapper<CommentReplayEntity> {
	
}
