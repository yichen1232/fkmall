package com.fangkuai.fk.member.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.member.dao.IntegrationChangeHistoryDao;
import com.fangkuai.fk.member.entity.IntegrationChangeHistoryEntity;
import com.fangkuai.fk.member.service.IntegrationChangeHistoryService;


@Service("integrationChangeHistoryService")
public class IntegrationChangeHistoryServiceImpl extends ServiceImpl<IntegrationChangeHistoryDao, IntegrationChangeHistoryEntity> implements IntegrationChangeHistoryService {

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        LambdaQueryWrapper<IntegrationChangeHistoryEntity> wrapper = new LambdaQueryWrapper<>();

        // 注意：这张表的"来源"列名是 source_tyoe（少个 p），实体也按这个名字映射，别写成 sourceType
        String memberId = str(params.get("memberId"));
        if (StringUtils.isNotBlank(memberId)) {
            wrapper.eq(IntegrationChangeHistoryEntity::getMemberId, Long.valueOf(memberId));
        }
        String sourceType = str(params.get("sourceTyoe"));
        if (StringUtils.isBlank(sourceType)) {
            sourceType = str(params.get("sourceType"));
        }
        if (StringUtils.isNotBlank(sourceType)) {
            wrapper.eq(IntegrationChangeHistoryEntity::getSourceTyoe, Integer.valueOf(sourceType));
        }
        String startTime = str(params.get("startTime"));
        if (StringUtils.isNotBlank(startTime)) {
            wrapper.ge(IntegrationChangeHistoryEntity::getCreateTime, startTime);
        }
        String endTime = str(params.get("endTime"));
        if (StringUtils.isNotBlank(endTime)) {
            wrapper.le(IntegrationChangeHistoryEntity::getCreateTime, endTime);
        }
        // key：按备注模糊（运营经常想找"某笔补偿"）
        String key = str(params.get("key"));
        if (StringUtils.isNotBlank(key)) {
            wrapper.like(IntegrationChangeHistoryEntity::getNote, key);
        }

        wrapper.orderByDesc(IntegrationChangeHistoryEntity::getCreateTime)
                .orderByDesc(IntegrationChangeHistoryEntity::getId);

        IPage<IntegrationChangeHistoryEntity> page = this.page(new Query<IntegrationChangeHistoryEntity>().getPage(params), wrapper);

        return new PageUtils(page);
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

}
