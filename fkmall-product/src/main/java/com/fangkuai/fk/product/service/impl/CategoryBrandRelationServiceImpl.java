package com.fangkuai.fk.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fangkuai.fk.product.dao.BrandDao;
import com.fangkuai.fk.product.dao.CategoryDao;
import com.fangkuai.fk.product.entity.BrandEntity;
import com.fangkuai.fk.product.entity.CategoryEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.CategoryBrandRelationDao;
import com.fangkuai.fk.product.entity.CategoryBrandRelationEntity;
import com.fangkuai.fk.product.service.CategoryBrandRelationService;


@Service("categoryBrandRelationService")
@RequiredArgsConstructor
public class CategoryBrandRelationServiceImpl extends ServiceImpl<CategoryBrandRelationDao, CategoryBrandRelationEntity> implements CategoryBrandRelationService {

    /*
     * 【必须 final】@RequiredArgsConstructor 只给 final / @NonNull 字段生成构造参数。
     * 原来这 4 个字段都是非 final 且没有 @Autowired，全部为 null：
     *   saveDetail()          -> brandDao/categoryDao 为 null，保存品牌-分类关联必 NPE
     *   getBrandsByCatId()    -> relationService/brandService 为 null，"按分类查品牌"必 NPE
     * 其中 relationService 是【自注入】，构造器注入会触发循环依赖（BeanCurrentlyInCreationException），
     * 所以直接删掉，改用 this.list(...)（本类本身就是 CategoryBrandRelationService）。
     *
     * 【为什么这里不再注入 BrandService，改用 BrandDao】
     * BrandServiceImpl 为了同步关联表，构造器注入了 CategoryBrandRelationService；
     * 如果本类再构造器注入 BrandService，两个 @RequiredArgsConstructor 就形成构造器环：
     *     categoryBrandRelationService -> brandService -> categoryBrandRelationService
     * Spring Boot 2.6+ 默认禁止循环引用，而构造器环连 allow-circular-references=true 也解不了
     * （提前暴露引用发生在实例化之后，构造器阶段没有半成品可借），启动直接报
     * "Is there an unresolvable circular reference?"。
     * 所以这里退一层，直接用 brandDao：
     *   MyBatis-Plus 的 ServiceImpl#getById(id) 内部就是 baseMapper.selectById(id)，
     *   逻辑删除等行为完全一致，语义等价，但不再构成 Bean 依赖。
     */
    private final BrandDao brandDao;

    private final CategoryDao categoryDao;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<CategoryBrandRelationEntity> page = this.page(
                new Query<CategoryBrandRelationEntity>().getPage(params),
                new QueryWrapper<CategoryBrandRelationEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public void saveDetail(CategoryBrandRelationEntity categoryBrandRelation) {
        Long brandId = categoryBrandRelation.getBrandId();
        Long catelogId = categoryBrandRelation.getCatelogId();

        BrandEntity brandEntity = brandDao.selectById(brandId);
        CategoryEntity categoryEntity = categoryDao.selectById(catelogId);

        categoryBrandRelation.setBrandName(brandEntity.getName());
        categoryBrandRelation.setCatelogName(categoryEntity.getName());

        this.save(categoryBrandRelation);
    }

    @Override
    public void updateBrand(Long brandId, String name) {
        CategoryBrandRelationEntity relationEntity = new CategoryBrandRelationEntity();
        relationEntity.setBrandId(brandId);
        relationEntity.setBrandName(name);
        this.update(relationEntity, new UpdateWrapper<CategoryBrandRelationEntity>().eq("brand_id", brandId));
    }


    @Override
    public void updateCascade(Long catId, String name) {
        this.baseMapper.updateCascade(catId, name);
    }


    @Override
    public List<BrandEntity> getBrandsByCatId(Long catId) {
        List<CategoryBrandRelationEntity> catelogId = this
                .list(new QueryWrapper<CategoryBrandRelationEntity>().eq("catelog_id", catId));
        List<BrandEntity> collect = catelogId.stream()
                .map(item -> brandDao.selectById(item.getBrandId()))
                .collect(Collectors.toList());

        return collect;
    }
}