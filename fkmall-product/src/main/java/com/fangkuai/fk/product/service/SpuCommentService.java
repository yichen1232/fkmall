package com.fangkuai.fk.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.product.entity.SpuCommentEntity;

import java.util.Map;

/**
 * 商品评价
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
public interface SpuCommentService extends IService<SpuCommentEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 批量审核评价：0 隐藏 / 1 显示
     *
     * @throws IllegalArgumentException 没选评论或状态值非法
     */
    void audit(java.util.Collection<Long> ids, Integer showStatus);
}

