package com.fangkuai.fk.product.service.impl;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.fangkuai.fk.product.service.CategoryBrandRelationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.BrandDao;
import com.fangkuai.fk.product.entity.BrandEntity;
import com.fangkuai.fk.product.service.BrandService;


@Service("brandService")
@RequiredArgsConstructor
public class BrandServiceImpl extends ServiceImpl<BrandDao, BrandEntity> implements BrandService {

    /*
     * 【必须 final】类上是 @RequiredArgsConstructor，它只给 final / @NonNull 字段生成构造参数。
     * 原来是非 final 且没有 @Autowired，这个字段永远是 null，
     * 于是 updateDetail() 里一调 categoryBrandRelationService.updateBrand(...) 就 NPE，
     * 表现为后台"品牌管理 -> 修改"直接 500。
     */
    private final CategoryBrandRelationService categoryBrandRelationService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        String key = (String) params.get("key");

        QueryWrapper<BrandEntity> queryWrapper = new QueryWrapper<>();
        if (!StringUtils.isBlank(key)) {
            queryWrapper
                    .eq("brand_id", key).or()
                    .like("name", key);
        }

        IPage<BrandEntity> page = this.page(
                new Query<BrandEntity>().getPage(params),
                queryWrapper
        );

        return new PageUtils(page);
    }

    @Override
    public void updateDetail(BrandEntity brand) {
        this.updateById(brand);
        if (!StringUtils.isEmpty(brand.getName())) {
            categoryBrandRelationService.updateBrand(brand.getBrandId(),brand.getName());

            //TODO 更新其他关联
        }
    }
}