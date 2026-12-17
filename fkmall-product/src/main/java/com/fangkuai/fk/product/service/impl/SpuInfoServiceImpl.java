package com.fangkuai.fk.product.service.impl;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fangkuai.common.constant.ProductConstant;
import com.fangkuai.common.es.SkuEsModel;
import com.fangkuai.common.to.SkuHasStockVo;
import com.fangkuai.common.to.SkuReductionTo;
import com.fangkuai.common.to.SpuBoundTo;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.product.entity.*;
import com.fangkuai.fk.product.feign.CouponFeignService;
import com.fangkuai.fk.product.feign.SearchFeignService;
import com.fangkuai.fk.product.feign.WareFeignService;
import com.fangkuai.fk.product.service.*;
import com.fangkuai.fk.product.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.SpuInfoDao;
// @GlobalTransactional 在 seata 的 spring 包里（org.apache.seata / io.seata 两种坐标都是这个全类名）
import io.seata.spring.annotation.GlobalTransactional;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Service("spuInfoService")
@RequiredArgsConstructor
public class SpuInfoServiceImpl extends ServiceImpl<SpuInfoDao, SpuInfoEntity> implements SpuInfoService {

    private final AttrServiceImpl attrService;
    private final SpuInfoDescService spuInfoDescService;
    private final SpuImagesService imagesService;
    private final ProductAttrValueServiceImpl attrValueService;
    private final SkuInfoServiceImpl skuInfoService;
    private final SkuImagesService skuImagesService;
    private final SkuSaleAttrValueService skuSaleAttrValueService;
    private final CouponFeignService couponFeignService;
    private final BrandService brandService;
    private final CategoryServiceImpl categoryService;
    private final WareFeignService wareFeignService;
    private final SearchFeignService searchFeignService;


    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<SpuInfoEntity> page = this.page(
                new Query<SpuInfoEntity>().getPage(params),
                new QueryWrapper<SpuInfoEntity>()
        );

        return new PageUtils(page);
    }

    /**
     * 新增商品（SPU = Standard Product Unit，标准化产品单元）。
     *
     * 这是整个商品模块最核心、最长的一个方法：一次"发布商品"要往 7 张表里写数据，

     * @param vo 前端"发布商品"页面提交的全部数据
     */
    @Override
    /*
     * 【@GlobalTransactional 而不是只用 @Transactional】
     * 这个方法不只写 pms 库：中间还会 Feign 调 coupon 服务写 sms 库的
     *   sms_spu_bounds（积分）、sms_sku_ladder（阶梯价）、
     *   sms_sku_full_reduction（满减）、sms_member_price（会员价）。
     * 本地事务只能回滚 pms 这边，coupon 那边一旦提交就回不掉了 ——
     * 结果就是"商品没保存成功，但优惠/积分脏数据留下来了"。
     * 标上 @GlobalTransactional 后由 TC 统一协调，任一步失败整体回滚。
     *
     * 这里把 @Transactional 注释掉、只留 @GlobalTransactional：
     * 全局事务本身已经带本地事务，两个一起开容易出现"本地先提交、全局后回滚"的窗口。
     *
     * 前置条件：fk_pms 要有 undo_log 表（见 docker/seata/undo_log.sql）；
     * 环境没起 Seata 就把 yml 里 seata.enabled 改成 false，退化成纯本地事务。
     */
//    @Transactional(rollbackFor = Exception.class)
    @GlobalTransactional(rollbackFor = Exception.class)
    public void saveSpuInfo(SpuSaveVo vo) {
        // ============ 1、保存 spu 基本信息：pms_spu_info ============
        SpuInfoEntity infoEntity = new SpuInfoEntity();
        BeanUtils.copyProperties(vo, infoEntity);
        infoEntity.setCreateTime(new Date());
        infoEntity.setUpdateTime(new Date());
        saveBaseSpuInfo(infoEntity);
        // 插入后 MyBatis-Plus 会把自增主键回填到 infoEntity，下面所有子表都靠 infoEntity.getId() 关联

        // ============ 2、保存 spu 的描述图片：pms_spu_info_desc ============
        List<String> decript = vo.getDecript();
        SpuInfoDescEntity descEntity = new SpuInfoDescEntity();
        descEntity.setSpuId(infoEntity.getId());
        descEntity.setDecript(String.join(",", decript));
        spuInfoDescService.saveSpuInfoDesc(descEntity);

        // ============ 3、保存 spu 的图片集：pms_spu_images ============
        // 一行一张图，所以交给 service 批量保存（内部是 saveBatch）
        List<String> images = vo.getImages();
        imagesService.saveImages(infoEntity.getId(), images);

        // ============ 4、保存 spu 的规格参数：pms_product_attr_value ============
        List<BaseAttrs> baseAttrs = vo.getBaseAttrs();
        List<ProductAttrValueEntity> collect = baseAttrs.stream().map(attr -> {
            ProductAttrValueEntity valueEntity = new ProductAttrValueEntity();
            valueEntity.setAttrId(attr.getAttrId());
            // 【隐患】如果 attrId 对应的属性已被删除，getById 会返回 null，下一行 getAttrName() 直接 NPE
            AttrEntity id = attrService.getById(attr.getAttrId());
            valueEntity.setAttrName(id.getAttrName());
            valueEntity.setAttrValue(attr.getAttrValues());
            valueEntity.setQuickShow(attr.getShowDesc());
            valueEntity.setSpuId(infoEntity.getId());

            return valueEntity;
        }).collect(Collectors.toList());
        attrValueService.saveProduvtAttr(collect);

        // ============ 5、保存 spu 的积分信息：跨服务 -> sms_spu_bounds ============
        // 积分/成长值规则属于优惠券微服务（fkmall-coupon），要用 Feign 远程保存，
        // 所以先把本地 Bounds 转成远程约定的 SpuBoundTo（对方接口的参数类型）。
        Bounds bounds = vo.getBounds();
        SpuBoundTo spuBoundTo = new SpuBoundTo();
        BeanUtils.copyProperties(bounds, spuBoundTo);
        spuBoundTo.setSpuId(infoEntity.getId());
        R r = couponFeignService.saveSpuBounds(spuBoundTo);
        if (r.getCode() != 0){
            // 远程失败只记日志、不抛异常：当前没有分布式事务，抛了也回滚不了对方已经写入的数据
            log.error("远程保存sku积分信息失败");
        }

        // ============ 6、保存当前 spu 下所有 sku：pms_sku_info 及其子表 ============
        // 一个 spu（iPhone 15）对应多个 sku（颜色×容量组合），前端把它们放在 skus 里一次提交
        List<Skus> skus = vo.getSkus();
        if(skus != null && skus.size() > 0){
            skus.forEach(item ->{
                // 6.1 先确定这个 sku 的默认图：遍历它的图片，找 defaultImg == 1 的那张
                String defaultImg = "";
                // 【隐患】item.getImages() 为 null 时会 NPE
                for (Images image : item.getImages()){
                    if (image.getDefaultImg() == 1){
                        defaultImg = image.getImgUrl();
                    }
                }

                // 6.2 sku 基本信息：pms_sku_info
                // 商品名、价格、重量、副标题等来自前端（copyProperties），
                // 但 brandId / catalogId 属于 spu 级别，要取 spu 的；
                // saleCount 初始化 0（销量），spuId 才是两者之间的关联字段。
                SkuInfoEntity skuInfoEntity =new SkuInfoEntity();
                BeanUtils.copyProperties(item,skuInfoEntity);
                skuInfoEntity.setBrandId(infoEntity.getBrandId());
                skuInfoEntity.setCatalogId(infoEntity.getCatalogId());
                skuInfoEntity.setSaleCount(0L);
                skuInfoEntity.setSpuId(infoEntity.getId());
                skuInfoEntity.setSkuDefaultImg(defaultImg);
                // 包邮是 SKU 级的：发布商品时把 SPU 上填的"是否包邮"抄给每个 SKU
                skuInfoEntity.setFreeShipping(infoEntity.getFreeShipping() == null ? 0 : infoEntity.getFreeShipping());
                skuInfoService.setSkuInfo(skuInfoEntity);

                // 插入后主键回填，下面 sku 的图片/销售属性/优惠都靠这个 skuId 关联
                Long skuId = skuInfoEntity.getSkuId();

                // 6.3 sku 的图片：pms_sku_images
                // sku 的图片直接来自前端 sku 自己的 images（不是 spu 的图片集），
                List<SkuImagesEntity> imagesEntities = item.getImages().stream().map(img -> {
                    SkuImagesEntity skuImagesEntity = new SkuImagesEntity();

                    skuImagesEntity.setSkuId(skuId);
                    skuImagesEntity.setImgUrl(img.getImgUrl());
                    skuImagesEntity.setDefaultImg(img.getDefaultImg());

                    return skuImagesEntity;
                }).collect(Collectors.toList());
                //sku的图片信息
                //TODO 没有图片：路径无需保存
                skuImagesService.saveBatch(imagesEntities);

                // 6.4 sku 的销售属性：pms_sku_sale_attr_value
                // 记录"这个 sku 在哪些销售属性上取什么值"，例如 颜色=黑色、容量=256G。
                // 商品详情页就是靠这张表反查出"选了黑色+256G 应该跳到哪个 sku"。
                List<Attr> attr = item.getAttr();
                List<SkuSaleAttrValueEntity> skuSaleAttrValueEntities = attr.stream().map(a -> {
                    SkuSaleAttrValueEntity skuSaleAttrValueEntity = new SkuSaleAttrValueEntity();
                    BeanUtils.copyProperties(a, skuSaleAttrValueEntity);
                    skuSaleAttrValueEntity.setSkuId(skuId);

                    return skuSaleAttrValueEntity;

                }).collect(Collectors.toList());
                skuSaleAttrValueService.saveBatch(skuSaleAttrValueEntities);

                // 6.5 sku 的优惠与价格信息：跨服务 -> sms_sku_ladder / sms_sku_full_reduction / sms_member_price
                SkuReductionTo skuReductionTo = new SkuReductionTo();
                BeanUtils.copyProperties(item, skuReductionTo);
                skuReductionTo.setSkuId(skuId);
                if (skuReductionTo.getMemberPrice() != null || skuReductionTo.getFullPrice()
                        .compareTo(new BigDecimal("0")) ==1) {
                    R r1 = couponFeignService.saveSkuReduction(skuReductionTo);
                    if (r1.getCode() != 0) {
                        log.error("远程保存sku优惠和价格信息失败");
                    }
                }
            });
        }
    }

    /**
     * 只负责把 spu 主表插进去（抽出来是为了让主流程更清爽）。
     * 注意：这里用的是 baseMapper.insert 而不是 this.save，
     * 效果一样，但 insert 是 MyBatis-Plus 最底层的方法，不会有额外钩子。
     */
    private void saveBaseSpuInfo(SpuInfoEntity infoEntity) {this.baseMapper.insert(infoEntity);
    }

    @Override
    public PageUtils queryPageByCibdition(Map<String, Object> params) {
        QueryWrapper<SpuInfoEntity> wrapper = new QueryWrapper<>();

        String key = (String) params.get("key");
        // 不能写 key.toString()：前端列表请求不带 key 时这里是 null，会直接 NPE
        if(!StringUtils.isEmpty(key)){
            wrapper.and(w ->{
                w.eq("id",key).or().like("spu_name",key);
            });
        }

        String status = (String) params.get("status");
        if(!StringUtils.isEmpty(status)){
            wrapper.eq("publish_status",status);
        }

        String brandId = (String) params.get("brandId");
        /*
         * 【"0" 要跳过】后台"商品列表"的品牌/分类下拉默认值是 0（表示全部）。
         * 不跳过就会拼出 brand_id=0 / catalog_id=0，SQL 能跑但结果恒为空，
         * 表现为"打开列表一条数据都没有"，而且是静默的，很难定位。
         * 参数名有 catalogId / catelogId 两种写法，两个都接。
         */
        if(!StringUtils.isEmpty(brandId) && !"0".equalsIgnoreCase(brandId)){
            wrapper.eq("brand_id",brandId);
        }

        String catalogId = (String) params.get("catalogId");
        if(StringUtils.isEmpty(catalogId)){
            catalogId = (String) params.get("catelogId");
        }
        if(!StringUtils.isEmpty(catalogId) && !"0".equalsIgnoreCase(catalogId)){
            wrapper.eq("catalog_id",catalogId);
        }

        IPage<SpuInfoEntity> page = this.page(
                new Query<SpuInfoEntity>().getPage(params),
                wrapper
        );

        return new PageUtils(page);
    }

    /**
     * 商品上架：把 SPU 下的所有 SKU 组装成检索模型，写入 ES 的 product 索引。
     *
     * <p>整体链路：pms 库（sku / 属性 / 品牌 / 分类）+ wms 库（库存）→ SkuEsModel → fkmall-search → ES
     *
     * @param spuId 要上架的 SPU
     */
    @Override
    /*
     * 上架同样跨服务：先查 pms 的 sku/属性，远程查 wms 的库存，
     * 最后把状态写回 pms_spu_info + 把文档写进 ES。
     * 用全局事务保证"状态已改、但 ES 没写进去"这种中间态能被整体回滚/重试。
     */
    @GlobalTransactional(rollbackFor = Exception.class)
    public void up(Long spuId) {

        List<SkuInfoEntity> skus = skuInfoService.getSkusBySpuId(spuId);
        if (skus == null || skus.isEmpty()) {
            throw new RuntimeException("SPU[" + spuId + "] 下没有 SKU，无法上架");
        }
        List<Long> skuIdList = skus.stream().map(SkuInfoEntity::getSkuId).collect(Collectors.toList());

        // ============ 2、规格属性：只保留 search_type = 1 的 ============
        List<ProductAttrValueEntity> baseAttrs = attrValueService.baseAttrlistforspu(spuId);
        List<Long> attrIds = baseAttrs.stream()
                .map(ProductAttrValueEntity::getAttrId)
                .collect(Collectors.toList());

        // 空集合必须跳过这次查询：否则 SQL 会拼成 attr_id in ()，MySQL 直接语法错误
        List<Long> searchAttrIds = attrIds.isEmpty()
                ? Collections.emptyList()
                : attrService.selectSearchAttrIds(attrIds);

        Set<Long> idSet = new HashSet<>(searchAttrIds);
        List<SkuEsModel.Attrs> attrsList = baseAttrs.stream()
                .filter(attr -> idSet.contains(attr.getAttrId()))
                .map(attr -> {
                    SkuEsModel.Attrs esAttr = new SkuEsModel.Attrs();
                    BeanUtils.copyProperties(attr, esAttr);
                    return esAttr;
                })
                .collect(Collectors.toList());

        // ============ 3、库存：一次批量远程调用 ============

        /*
         * 【查询失败要兜底成"有货"，不是"无货"】
         * 库存查不到时 setHasStock(true)：宁可让商品先能被搜到，
         * 也不要因为库存服务抖一下就把它藏起来。
         * 注意这里不能用"空 Map"表示失败：空 Map 会让每个 sku 都 getOrDefault(...,false)，
         * 结果是新上架的商品全部 hasStock=false，检索页一旦勾了"仅显示有货"就一个都看不到，
         * 而且没有任何报错，非常难查。
         */
        Map<Long, Boolean> stockMap = null;
        try {
            List<SkuHasStockVo> hasStockList = wareFeignService.getSkusHasStock(skuIdList);
            if (hasStockList != null) {
                stockMap = hasStockList.stream().collect(Collectors.toMap(
                        SkuHasStockVo::getSkuId,
                        vo -> Boolean.TRUE.equals(vo.getHasStock()),
                        (oldVal, newVal) -> oldVal));
            }
        } catch (Exception e) {
            // 库存服务不可用不应该让整个上架失败：本次按「有货」兜底，等下次上架/补偿任务再修正
            log.error("远程查询库存失败，skuIds={}，本次全部按有库存处理", skuIdList, e);
        }

        // ============ 4、品牌 / 分类：同一个 SPU 下所有 SKU 通常相同，缓存一次即可 ============
        Map<Long, BrandEntity> brandCache = new HashMap<>();
        Map<Long, CategoryEntity> categoryCache = new HashMap<>();
        Map<Long, Boolean> finalStockMap = stockMap;

        List<SkuEsModel> skuEsModels = skus.stream().map(sku -> {
            SkuEsModel skuEsModel = new SkuEsModel();
            // 同名属性自动拷贝：skuId / spuId / skuTitle / saleCount / brandId / catalogId
            BeanUtils.copyProperties(sku, skuEsModel);
            // 字段名对不上，手动映射
            skuEsModel.setSkuPrice(sku.getPrice());
            skuEsModel.setSkuImg(sku.getSkuDefaultImg());

            // 默认有货；只有库存真的查到了，才按返回结果覆盖
            skuEsModel.setHasStock(Boolean.TRUE);
            if (finalStockMap != null && finalStockMap.get(sku.getSkuId()) != null) {
                skuEsModel.setHasStock(finalStockMap.get(sku.getSkuId()));
            }
            // 热度评分：新上架统一 0，
            skuEsModel.setHotScore(0L);

            BrandEntity brand = brandCache.computeIfAbsent(sku.getBrandId(), brandService::getById);
            if (brand != null) {
                skuEsModel.setBrandName(brand.getName());
                skuEsModel.setBrandImg(brand.getLogo());
            }

            CategoryEntity catalog = categoryCache.computeIfAbsent(sku.getCatalogId(), categoryService::getById);
            if (catalog != null) {
                skuEsModel.setCatalogName(catalog.getName());
            }

            // 设置检索属性（nested）
            skuEsModel.setAttrs(attrsList);
            return skuEsModel;
        }).collect(Collectors.toList());

        // ============ 5、保存到 ES：交给检索服务 ============
        Boolean saved = searchFeignService.productStatusUp(skuEsModels);
        if (!Boolean.TRUE.equals(saved)) {
            // 写 ES 失败：不抛异常，只记日志、不改状态，等人工重试或补偿任务
            // 此时 spu 仍是「未上架」，用户可以直接再点上架一次
            log.error("商品上架失败：写入 ES 出错，spuId={}，状态保持未上架", spuId);
            return;
        }

        // ============ 6、更新 SPU 发布状态为「已上架」 ============
        SpuInfoEntity spuInfo = new SpuInfoEntity();
        spuInfo.setId(spuId);
        spuInfo.setPublishStatus(ProductConstant.ProductStatusEnum.SPU_UP.getCode());
        this.updateById(spuInfo);

        log.info("商品上架成功，spuId={}，SKU 数量={}", spuId, skuEsModels.size());
    }


    @Override
    public SpuInfoEntity getSpuInfoBySkuID(Long skuId) {
        SkuInfoEntity byId = skuInfoService.getById(skuId);
        Long spuId = byId.getSpuId();
        SpuInfoEntity spuInfoEntity = this.getById(spuId);
        return spuInfoEntity;
    }

    /**
     * 设置商品是否包邮
     *
     * <p>只 set free_shipping 一列（updateById(整实体) 会把前端没传的字段刷成 null）。
     * 包邮语义：这段运费由商家承担，买家结算时不付。
     */
    @Override
    public void updateFreeShipping(Long spuId, Integer freeShipping) {
        if (spuId == null) {
            throw new IllegalArgumentException("spuId 不能为空");
        }
        if (freeShipping == null || (freeShipping != 0 && freeShipping != 1)) {
            throw new IllegalArgumentException("freeShipping 只能是 1(包邮) 或 0(不包邮)");
        }

        this.update(new LambdaUpdateWrapper<SpuInfoEntity>()
                .eq(SpuInfoEntity::getId, spuId)
                .set(SpuInfoEntity::getFreeShipping, freeShipping));

        /*
         * 包邮真正的判断依据在 SKU 上，所以 SPU 级别改完必须把它的 SKU 一起刷，
         * 否则会出现「商品列表显示包邮、下单却照样收运费」的割裂。
         */
        skuInfoService.update(new LambdaUpdateWrapper<SkuInfoEntity>()
                .eq(SkuInfoEntity::getSpuId, spuId)
                .set(SkuInfoEntity::getFreeShipping, freeShipping));
    }

    /**
     * 按 SKU 批量查包邮状态
     *
     * <p>给下单用：订单服务把购物车里的 skuId 传过来，拿回 skuId -> 0/1 的映射，
     * 再判断这一单的商品是不是「全部包邮」。
     *
     * <p>没查到的 skuId 也补一个 0：宁可算不包邮，也不能让买家少付运费。
     */
    @Override
    public Map<Long, Integer> getSkuFreeShipping(List<Long> skuIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (skuIds == null || skuIds.isEmpty()) {
            return result;
        }
        List<Long> ids = skuIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return result;
        }

        for (SkuFreeShippingVo vo : this.baseMapper.selectSkuFreeShipping(ids)) {
            if (vo == null || vo.getSkuId() == null) {
                continue;
            }
            // free_shipping 为 null 按不包邮算（列表页默认值也是 0）
            result.put(vo.getSkuId(), vo.getFreeShipping() == null ? 0 : vo.getFreeShipping());
        }
        for (Long id : ids) {
            result.putIfAbsent(id, 0);
        }
        return result;
    }

    /**
     * 按 SPU 批量查包邮状态
     *
     * <p>只取 id + free_shipping 两列，别把整行 SPU 拉回来（列表页一页可能十几个 SPU）。
     * 查不到的 SPU 不补 0：前端拿不到就当不包邮，和列表默认值一致。
     */
    @Override
    public Map<Long, Integer> getSpuFreeShipping(List<Long> spuIds) {
        Map<Long, Integer> result = new HashMap<>();
        if (spuIds == null || spuIds.isEmpty()) {
            return result;
        }
        List<Long> ids = spuIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return result;
        }

        List<SpuInfoEntity> list = this.list(new QueryWrapper<SpuInfoEntity>()
                .select("id", "free_shipping")
                .in("id", ids));
        for (SpuInfoEntity entity : list) {
            result.put(entity.getId(), entity.getFreeShipping() == null ? 0 : entity.getFreeShipping());
        }
        return result;
    }
}