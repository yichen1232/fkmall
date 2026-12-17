package com.fangkuai.fk.product.service.impl;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.fangkuai.fk.product.dao.AttrAttrgroupRelationDao;
import com.fangkuai.fk.product.entity.AttrEntity;
import com.fangkuai.fk.product.service.AttrService;
import com.fangkuai.fk.product.vo.AttrGroupWithAttrsVo;
import com.fangkuai.fk.product.vo.SpuItemAttrGroupVo;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.AttrGroupDao;
import com.fangkuai.fk.product.entity.AttrGroupEntity;
import com.fangkuai.fk.product.service.AttrGroupService;


@Service("attrGroupService")
@RequiredArgsConstructor
public class AttrGroupServiceImpl extends ServiceImpl<AttrGroupDao, AttrGroupEntity> implements AttrGroupService {

    /*
     * 【必须 final + 走 @RequiredArgsConstructor】原来这里写了手写构造器，只注入了
     * attrAttrgroupRelationDao，attrService 从头到尾没人赋值 -> null，
     * 于是 getAttrGroupWithAttrsByCatelogId() 一调 attrService.getRelationAttr(...) 就 NPE，
     * 表现为 /product/attrgroup/{catelogId}/withattr（分组带属性，规格参数页的数据源）必 500。
     */
    private final AttrAttrgroupRelationDao attrAttrgroupRelationDao;
    private final AttrService attrService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<AttrGroupEntity> page = this.page(
                new Query<AttrGroupEntity>().getPage(params),
                new QueryWrapper<AttrGroupEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public PageUtils queryPage(Map<String, Object> params, Long catelogId) {
        String key = (String) params.get("key");

        QueryWrapper<AttrGroupEntity> wrapper = new QueryWrapper<>();

        if (!StringUtils.isEmpty(key)) {
            // 同 SkuInfoServiceImpl：key 的两个条件必须用 and(...) 包住，否则 OR 会打散后面的筛选
            wrapper.and((obj) -> {
                obj.eq("attr_group_id", key).or().like("attr_group_name", key);
            });
        }

        /*
         * 【catelogId=0 表示"查全部分组"】
         * 原来的写法是先无条件 .eq("catelog_id", catelogId)，再在 catelogId==0 的分支里又 eq 一次，
         * 等于永远带着 catelog_id=0 这个条件 —— 后台没选分类时列表恒为空。
         * 这里只在真的选了分类时才加这个条件。
         */
        if (catelogId == 0) {
            IPage<AttrGroupEntity> page = this.page(
                    new Query<AttrGroupEntity>().getPage(params),
                    wrapper
            );
            return new PageUtils(page);
        } else {
            wrapper.eq("catelog_id", catelogId);
            IPage<AttrGroupEntity> page = this.page(new Query<AttrGroupEntity>().getPage(params), wrapper);
            return new PageUtils(page);
        }
    }

    @Override
    public List<AttrGroupWithAttrsVo> getAttrGroupWithAttrsByCatelogId(Long catelogId) {
        List<AttrGroupEntity> attrGroupEntities = this.list(new QueryWrapper<AttrGroupEntity>()
                .eq("catelog_id", catelogId));

        List<AttrGroupWithAttrsVo> collect = attrGroupEntities.stream().map(group -> {
            AttrGroupWithAttrsVo attrsVo = new AttrGroupWithAttrsVo();
            BeanUtils.copyProperties(group, attrsVo);
            List<AttrEntity> attrs = attrService.getRelationAttr(attrsVo.getAttrGroupId());
            attrsVo.setAttrs(attrs);
            return attrsVo;
        }).collect(Collectors.toList());
        return collect;
    }

    @Override
    public List<SpuItemAttrGroupVo> getAttrGroupWithAttrsBySpuId(Long spuId, Long catalogId) {
        AttrGroupDao attrGroupDao = this.getBaseMapper();
        List<SpuItemAttrGroupVo> attrGroupWithAttrsBySpuId = attrGroupDao.getAttrGroupWithAttrsBySpuId(spuId, catalogId);
        return attrGroupWithAttrsBySpuId;
    }
}
