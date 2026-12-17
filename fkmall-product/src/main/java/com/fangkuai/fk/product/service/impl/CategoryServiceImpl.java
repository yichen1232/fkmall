package com.fangkuai.fk.product.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.fangkuai.fk.product.service.CategoryBrandRelationService;
import com.fangkuai.fk.product.vo.Catelog2Vo;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.CategoryDao;
import com.fangkuai.fk.product.entity.CategoryBrandRelationEntity;
import com.fangkuai.fk.product.entity.CategoryEntity;
import com.fangkuai.fk.product.service.CategoryService;


@Service("categoryService")
@RequiredArgsConstructor
public class CategoryServiceImpl extends ServiceImpl<CategoryDao, CategoryEntity> implements CategoryService {


    private final CategoryBrandRelationService categoryBrandRelationService;
    private final StringRedisTemplate redisTemplate;
    private final RedissonClient redisson;
//    private Map<String,Object> cache = new HashMap<>();


    private static final Comparator<CategoryEntity> CATEGORY_ORDER =
            Comparator.comparing(CategoryEntity::getSort,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(CategoryEntity::getCatId);

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<CategoryEntity> page = this.page(
                new Query<CategoryEntity>().getPage(params),
                new QueryWrapper<CategoryEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public List<CategoryEntity> listWithTree() {
        //1.查出所有分类
        List<CategoryEntity> entities = baseMapper.selectList(null);

        List<CategoryEntity> level1Menus = entities.stream().filter(categoryEntity ->
                categoryEntity.getParentCid() == 0
        ).map((menu) -> {
            menu.setChildren(getChildren(menu, entities));
            return menu;
        }).sorted((menu1, menu2) -> {
            return (menu1.getSort() == null ? 0 : menu1.getSort()) - (menu2.getSort() == null ? 0 : menu2.getSort());
        }).collect(Collectors.toList());

        //2.组装成树状结构
        return level1Menus;
    }

    private List<CategoryEntity> getChildren(CategoryEntity root, List<CategoryEntity> all) {

        List<CategoryEntity> children = all.stream().filter(categoryEntity -> {
            // 注意：parentCid 和 catId 都是 Long（包装类型），不能用 == 比较！

            return categoryEntity.getParentCid().equals(root.getCatId());
        }).map(categoryEntity -> {
            categoryEntity.setChildren(getChildren(categoryEntity, all));
            return categoryEntity;
        }).sorted((menu1, menu2) -> {
            return (menu1.getSort() == null ? 0 : menu1.getSort()) - (menu2.getSort() == null ? 0 : menu2.getSort());
        }).collect(Collectors.toList());

        return children;
    }

    @CacheEvict(value = "category", allEntries = true)
    @Override
    public void removeMenuByIds(List<Long> list) {
        /*
         * 【删除前必须做两个校验】（旧实现只做了第 2 个，第 1 个留的是 TODO，这里补上）
         *
         * 1) 有没有子分类：pms_category 是逻辑删除，父分类被删掉后子分类还留在表里，
         *    但 listWithTree 是按 parent_cid 组树的，父节点没了这些子分类就成了"孤儿"，
         *    既不显示也删不掉。
         * 2) 有没有被品牌关联引用：pms_category_brand_relation 里还挂着这个分类的话，
         *    删完分类这些关联记录就悬空了（"分类关联品牌"页会查出空分类名），
         *    而且前端"关联分类"再保存会继续引用一个不存在的分类。
         *
         * 注意这里抛的是 RuntimeException：Controller 层没有单独 catch，
         * 交给全局异常处理返回 500 + 这个中文提示，后台能直接看到原因。
         */
        Long childrenCount = this.count(new QueryWrapper<CategoryEntity>().in("parent_cid", list));
        if (childrenCount != null && childrenCount > 0) {
            throw new RuntimeException("该菜单下面还有子菜单，无法删除!");
        }

        List<CategoryBrandRelationEntity> relationList = categoryBrandRelationService.list(
                new QueryWrapper<CategoryBrandRelationEntity>().in("catelog_id", list));
        if (relationList != null && !relationList.isEmpty()) {
            throw new RuntimeException("该菜单下面还有属性，无法删除!");
        }

        baseMapper.deleteByIds(list);
        // 旧的失效动作（手写缓存时代）：删 Redis 里的 catelogJSON。
        // 现在缓存由 @CacheEvict 统一管理，这一行保留但已无实际作用，不影响功能。
        redisTemplate.delete("catelogJSON");
    }

    @Override
    public Long[] findCatelogPath(Long catelogId) {
        List<Long> paths = new ArrayList<>();

        // 这时 paths 里的顺序是 [自己, 父, 祖父]，即从下往上
        findParentPath(catelogId, paths);

        // 反转为 [一级, 二级, 三级]，前端级联选择器要的就是这个顺序
        Collections.reverse(paths);


        return paths.toArray(new Long[0]);
    }

    private List<Long> findParentPath(Long catelogId, List<Long> paths) {
        if (catelogId == null) {
            return paths;
        }
        paths.add(catelogId);
        CategoryEntity byId = this.getById(catelogId);
        // 传了不存在的 id 时 getById 返回 null，直接 getParentCid() 会 NPE
        if (byId != null && byId.getParentCid() != null && byId.getParentCid() != 0) {
            findParentPath(byId.getParentCid(), paths);
        }
        return paths;
    }
//      1.
//    @Caching(evict = {
//            @CacheEvict(value = {"category"}, key = "'getLevel1Categories'"),
//            @CacheEvict(value = {"category"}, key = "'getCatelogJson'")
//    })
    //2.
    @CacheEvict(value = "category", allEntries = true)
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCascade(CategoryEntity category) {
        this.updateById(category);
        categoryBrandRelationService.updateCascade(category.getCatId(), category.getName());
        // 分类数据变了，缓存必须失效；否则首页会一直用旧缓存，直到 TTL（1 天）到期
        redisTemplate.delete("catelogJSON");
    }

    @Cacheable(value = {"category"}, key = "#root.method.name", sync = true)
    @Override
    public List<CategoryEntity> getLevel1Categories() {
        // 不写 ORDER BY：排序规则统一由 CATEGORY_ORDER 提供（原因见该常量的注释），
        // 保证与 /index/catalog.json 完全同序
        List<CategoryEntity> level1 = new ArrayList<>(baseMapper.selectList(
                new QueryWrapper<CategoryEntity>().eq("parent_cid", 0)));
        level1.sort(CATEGORY_ORDER);
        return level1;
    }

    @Cacheable(value = "category", key = "#root.methodName")
    @Override
    public Map<String, List<Catelog2Vo>> getCatelogJson() {
        // 缓存已完全交给 @Cacheable（Redis key = category::getCatelogJson）。
        // 原来手写的那套「读 catelogJSON → 加分布式锁 → 双重检查 → 回填缓存」已经整体搬到
        // 测试类 CategoryCacheManualReferenceTests，保留复习用，不再参与业务链路。

        // 1. 只查一次库，把全部分类捞进内存。
        //    用 new ArrayList<> 包一层再排序：不依赖 MyBatis 返回的 List 是否可变（实现细节）

        List<CategoryEntity> all = new ArrayList<>(baseMapper.selectList(null));

        // 排序规则唯一来源：CATEGORY_ORDER（sort 升序 → null 排最后 → catId 兜底）
        all.sort(CATEGORY_ORDER);

        // 2. 按 parentCid 分桶：把「逐条查库」和「反复全量 stream 过滤」都降为一次 O(n) 遍历 + O(1) 查找
        Map<Long, List<CategoryEntity>> childrenByParentCid = all.stream()
                .filter(c -> c.getParentCid() != null)
                .collect(Collectors.groupingBy(CategoryEntity::getParentCid,
                        LinkedHashMap::new, Collectors.toList()));

        // 3. 一级分类直接从桶里取，不必再发一次 eq(parent_cid, 0)
        List<CategoryEntity> level1Categories = childrenByParentCid.getOrDefault(0L, List.of());

        // 用 LinkedHashMap 保序（toMap 默认的 HashMap 会让左侧菜单顺序随机）
        Map<String, List<Catelog2Vo>> result = new LinkedHashMap<>((int) (level1Categories.size() / 0.75f) + 1);

        for (CategoryEntity level1 : level1Categories) {
            List<Catelog2Vo> level2Vos = new ArrayList<>();
            for (CategoryEntity level2 : childrenByParentCid.getOrDefault(level1.getCatId(), List.of())) {
                Catelog2Vo vo2 = new Catelog2Vo(
                        level1.getCatId().toString(),
                        null,
                        level2.getCatId().toString(),
                        level2.getName());

                // 三级分类同样来自内存。
                vo2.setCatalog3List(childrenByParentCid.getOrDefault(level2.getCatId(), List.of()).stream()
                        .map(level3 -> new Catelog2Vo.Category3Vo(
                                level2.getCatId().toString(),
                                level3.getCatId().toString(),
                                level3.getName()))
                        .collect(Collectors.toList()));

                level2Vos.add(vo2);
            }
            result.put(level1.getCatId().toString(), level2Vos);
        }

        return result;
    }
}
