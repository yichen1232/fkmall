package com.fangkuai.fk.product.service.impl;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.SkuImagesDao;
import com.fangkuai.fk.product.entity.SkuImagesEntity;
import com.fangkuai.fk.product.service.SkuImagesService;


@Service("skuImagesService")
public class SkuImagesServiceImpl extends ServiceImpl<SkuImagesDao, SkuImagesEntity> implements SkuImagesService {

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        QueryWrapper<SkuImagesEntity> wrapper = new QueryWrapper<>();

        /*
         * 传 skuId 就只查这个 SKU 的图（后台「商品管理 → 上传图片」弹窗用）。
         * 两个坑：
         *   1) 前端不带参数时 get 出来是 null，toString() 直接 NPE；
         *   2) MySQL 里 0 = '' 恒为真，空串当条件会拼成 sku_id = 0，静默查不到数据。
         */
        Object skuId = params.get("skuId");
        if (skuId != null && org.springframework.util.StringUtils.hasText(skuId.toString())) {
            wrapper.eq("sku_id", skuId.toString());
        }
        // 排序小的在前，和 C 端详情页的展示顺序一致
        wrapper.orderByAsc("img_sort");

        IPage<SkuImagesEntity> page = this.page(
                new Query<SkuImagesEntity>().getPage(params),
                wrapper
        );

        return new PageUtils(page);
    }

    @Override
    public List<SkuImagesEntity> getImagesBySkuId(Long skuId) {
        SkuImagesDao imagesDao = this.baseMapper;
        List<SkuImagesEntity> images = imagesDao.selectList(new QueryWrapper<SkuImagesEntity>().eq("sku_id", skuId));
        return images;
    }
}