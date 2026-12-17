package com.fangkuai.fk.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.SpuCommentDao;
import com.fangkuai.fk.product.entity.SpuCommentEntity;
import com.fangkuai.fk.product.service.SpuCommentService;


@Service("spuCommentService")
public class SpuCommentServiceImpl extends ServiceImpl<SpuCommentDao, SpuCommentEntity> implements SpuCommentService {

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        LambdaQueryWrapper<SpuCommentEntity> wrapper = new LambdaQueryWrapper<>();

        // 商品 / 星级 / 显示状态 / 内容关键词，都可选
        String spuId = str(params.get("spuId"));
        if (StringUtils.isNotBlank(spuId)) {
            wrapper.eq(SpuCommentEntity::getSpuId, Long.valueOf(spuId));
        }
        String skuId = str(params.get("skuId"));
        if (StringUtils.isNotBlank(skuId)) {
            wrapper.eq(SpuCommentEntity::getSkuId, Long.valueOf(skuId));
        }
        String star = str(params.get("star"));
        if (StringUtils.isNotBlank(star)) {
            wrapper.eq(SpuCommentEntity::getStar, Integer.valueOf(star));
        }
        // showStatus：0/1 都是合法值，必须用 isNotBlank 判（前端没选时可能传空串，
        // MySQL 里 0 = '' 为真，直接 eq 会静默筛成"只看隐藏的"）
        String showStatus = str(params.get("showStatus"));
        if (StringUtils.isNotBlank(showStatus)) {
            wrapper.eq(SpuCommentEntity::getShowStatus, Integer.valueOf(showStatus));
        }
        String key = str(params.get("key"));
        if (StringUtils.isNotBlank(key)) {
            wrapper.and(w -> w.like(SpuCommentEntity::getContent, key)
                    .or().like(SpuCommentEntity::getSpuName, key)
                    .or().like(SpuCommentEntity::getMemberNickName, key));
        }

        // 最新的在前
        wrapper.orderByDesc(SpuCommentEntity::getCreateTime)
                .orderByDesc(SpuCommentEntity::getId);

        IPage<SpuCommentEntity> page = this.page(new Query<SpuCommentEntity>().getPage(params), wrapper);

        return new PageUtils(page);
    }

    /**
     * 批量审核：0 隐藏 / 1 显示
     *
     * <p>只更新 show_status 一列，别用 updateById 整实体更新 ——
     * 前端只传 id 和状态，整实体更新会把没传的字段（content/resources）刷成 null。
     */
    @Override
    public void audit(Collection<Long> ids, Integer showStatus) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("请先选择要审核的评论");
        }
        if (showStatus == null || (showStatus != 0 && showStatus != 1)) {
            throw new IllegalArgumentException("showStatus 只能是 1(显示) 或 0(隐藏)");
        }

        this.update(new LambdaUpdateWrapper<SpuCommentEntity>()
                .in(SpuCommentEntity::getId, ids)
                .set(SpuCommentEntity::getShowStatus, showStatus));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

}
