package com.fangkuai.fk.order.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.order.entity.OrderOperateHistoryEntity;

import java.util.Map;

/**
 * 订单操作历史记录
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
public interface OrderOperateHistoryService extends IService<OrderOperateHistoryEntity> {

    PageUtils queryPage(Map<String, Object> params);
}

