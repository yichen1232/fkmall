package com.fangkuai.fk.member.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.member.dao.GrowthChangeHistoryDao;
import com.fangkuai.fk.member.entity.GrowthChangeHistoryEntity;
import com.fangkuai.fk.member.service.GrowthChangeHistoryService;


@Service("growthChangeHistoryService")
public class GrowthChangeHistoryServiceImpl extends ServiceImpl<GrowthChangeHistoryDao, GrowthChangeHistoryEntity> implements GrowthChangeHistoryService {

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        LambdaQueryWrapper<GrowthChangeHistoryEntity> wrapper = new LambdaQueryWrapper<>();

        String memberId = str(params.get("memberId"));
        if (StringUtils.isNotBlank(memberId)) {
            wrapper.eq(GrowthChangeHistoryEntity::getMemberId, Long.valueOf(memberId));
        }
        String sourceType = str(params.get("sourceType"));
        if (StringUtils.isNotBlank(sourceType)) {
            wrapper.eq(GrowthChangeHistoryEntity::getSourceType, Integer.valueOf(sourceType));
        }
        String startTime = str(params.get("startTime"));
        if (StringUtils.isNotBlank(startTime)) {
            wrapper.ge(GrowthChangeHistoryEntity::getCreateTime, startTime);
        }
        String endTime = str(params.get("endTime"));
        if (StringUtils.isNotBlank(endTime)) {
            wrapper.le(GrowthChangeHistoryEntity::getCreateTime, endTime);
        }
        String key = str(params.get("key"));
        if (StringUtils.isNotBlank(key)) {
            wrapper.like(GrowthChangeHistoryEntity::getNote, key);
        }

        wrapper.orderByDesc(GrowthChangeHistoryEntity::getCreateTime)
                .orderByDesc(GrowthChangeHistoryEntity::getId);

        IPage<GrowthChangeHistoryEntity> page = this.page(new Query<GrowthChangeHistoryEntity>().getPage(params), wrapper);

        return new PageUtils(page);
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

}
