package com.fangkuai.fk.order.dao;

import com.fangkuai.fk.order.entity.OrderEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@Mapper
public interface OrderDao extends BaseMapper<OrderEntity> {
	
}
