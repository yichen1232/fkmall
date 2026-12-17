package com.fangkuai.fk.order.dao;

import com.fangkuai.fk.order.entity.PaymentInfoEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 支付信息表
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@Mapper
public interface PaymentInfoDao extends BaseMapper<PaymentInfoEntity> {
	
}
