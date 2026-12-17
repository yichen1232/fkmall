package com.fangkuai.fk.order.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.order.entity.MqMessageEntity;

import java.util.Map;

/**
 * 
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
public interface MqMessageService extends IService<MqMessageEntity> {

    PageUtils queryPage(Map<String, Object> params);
}

