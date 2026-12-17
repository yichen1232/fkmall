package com.fangkuai.fk.product.service.impl;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.product.entity.SkuImagesEntity;
import com.fangkuai.fk.product.entity.SpuInfoDescEntity;
import com.fangkuai.fk.product.feign.SeckillFeignService;
import com.fangkuai.fk.product.service.*;
import com.fangkuai.fk.product.vo.SeckillSkuVo;
import com.fangkuai.fk.product.vo.SkuItemSaleAttrVo;
import com.fangkuai.fk.product.vo.SkuItemVo;
import com.fangkuai.fk.product.vo.SpuItemAttrGroupVo;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.product.dao.SkuInfoDao;
import com.fangkuai.fk.product.entity.SkuInfoEntity;


@Service("skuInfoService")
@RequiredArgsConstructor
public class SkuInfoServiceImpl extends ServiceImpl<SkuInfoDao, SkuInfoEntity> implements SkuInfoService {

    private final SkuImagesService skuImagesService;
    private final SpuInfoDescService spuInfoDescService;
    private final AttrGroupService attrGroupService;
    private final SkuSaleAttrValueService skuSaleAttrValueService;
    private final ThreadPoolExecutor executor;
    private final SeckillFeignService seckillFeignService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<SkuInfoEntity> page = this.page(
                new Query<SkuInfoEntity>().getPage(params),
                new QueryWrapper<SkuInfoEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public void setSkuInfo(SkuInfoEntity skuInfoEntity) {
        baseMapper.insert(skuInfoEntity);
    }

    @Override
    public PageUtils queryPageByCondition(Map<String, Object> params) {
        QueryWrapper<SkuInfoEntity> wrapper = new QueryWrapper<SkuInfoEntity>();

        String key = (String) params.get("key");
        /*
         * 【三个细节】
         * 1) key 的两个条件必须用 and(...) 包起来。直接
         *      wrapper.eq("sku_id", key).or().like("sku_name", key)
         *    拼出来是 `sku_id=? OR sku_name LIKE ?`，后面再 .eq("brand_id", ...) 就变成
         *      sku_id=? OR sku_name LIKE ? AND brand_id=?
         *    AND 的优先级比 OR 高，OR 那段把品牌/分类/价格筛选整个打散了 —— 组合筛选结果错乱。
         * 2) key / catelogId / brandId 传 "0" 时表示"全部"，要跳过，否则 SQL 变成
         *    brand_id=0，列表恒为空（后台没选品牌时前端就传 0）。
         * 3) 分页参数名有 catelogId / catalogId 两种写法，两个都接。
         */
        if (!StringUtils.isEmpty(key) && !"0".equalsIgnoreCase(key)) {
            // 注意 lambda 参数不能和外层变量同名（外层也叫 wrapper 会报"已经定义了变量 wrapper"）
            wrapper.and((w) -> {
                w.eq("sku_id", key).or().like("sku_name", key);
            });
        }

        String brandId = (String) params.get("brandId");
        if (!StringUtils.isEmpty(brandId) && !"0".equalsIgnoreCase(brandId)) {
            wrapper.eq("brand_id", brandId);
        }

        String catalogId = (String) params.get("catalogId");
        if (StringUtils.isEmpty(catalogId)) {
            catalogId = (String) params.get("catelogId");
        }
        if (!StringUtils.isEmpty(catalogId) && !"0".equalsIgnoreCase(catalogId)) {
            wrapper.eq("catalog_id", catalogId);
        }

        String min = (String) params.get("min");
        if (!StringUtils.isEmpty(min)) {
            wrapper.ge("price", min);
        }

        String max = (String) params.get("max");
        if (!StringUtils.isEmpty(max)) {
            try {
                BigDecimal bigDecimal = new BigDecimal(max);
                if (bigDecimal.compareTo(new BigDecimal("0")) == 1) {
                    wrapper.le("price", max);
                }
            } catch (Exception e) {
            }
        }

        IPage<SkuInfoEntity> page = this.page(
                new Query<SkuInfoEntity>().getPage(params),
                wrapper
        );
        return new PageUtils(page);
    }


    @Override
    public List<SkuInfoEntity> getSkusBySpuId(Long spuId) {

        return this.list(new QueryWrapper<SkuInfoEntity>().eq("spu_id",spuId));
    }

    @Override
    public SkuItemVo item(Long skuId) throws ExecutionException, InterruptedException {
        SkuItemVo vo = new SkuItemVo();

        CompletableFuture<SkuInfoEntity> infoFuture = CompletableFuture.supplyAsync(() -> {
            //1.sku基本信息
            SkuInfoEntity info = getById(skuId);
            vo.setInfo(info);
            return info;
        }, executor);

        CompletableFuture<Void> saleAtrFuture = infoFuture.thenAcceptAsync(res -> {
            //3.销售属性

            List<SkuItemSaleAttrVo> saleAttrVos = skuSaleAttrValueService.getSaleAttrsBySpuId(res.getSpuId());
            vo.setSaleAttr(saleAttrVos);
        }, executor);

        CompletableFuture<Void> descFuture = infoFuture.thenAcceptAsync(res -> {
            //4.spu的介绍
            SpuInfoDescEntity descEntity = spuInfoDescService.getById(res.getSpuId());
            vo.setDesc(descEntity);
        }, executor);

        CompletableFuture<Void> baseAttrFuture = infoFuture.thenAcceptAsync(res -> {
            //5.spu的规格参数信息
            List<SpuItemAttrGroupVo> attrGroupVos = attrGroupService.getAttrGroupWithAttrsBySpuId(res.getSpuId(), res.getCatalogId());
            vo.setGroupAttrs(attrGroupVos);
        }, executor);


        //2.sku的图片信息
        CompletableFuture<Void> imageFuture = CompletableFuture.runAsync(() -> {
            List<SkuImagesEntity> images = skuImagesService.getImagesBySkuId(skuId);
            vo.setImages(images);
        }, executor);

        /*
         * 查询是否参加秒杀优惠
         *
         * 两层保护：
         * 1) try-catch：秒杀服务没起 / 超时的时候 feign 会抛异常，异常会顺着 CompletableFuture
         *    传到下面 allOf(...).get()，整个商品详情页直接 500。旧实现
         *    @FeignClient(fallback = ...)，但本项目商品服务没开 feign.sentinel.enabled，
         *    fallback 不会生效，所以用 try-catch 降级 —— 拿不到就当这件商品没参加秒杀。
         * 2) endTime 判断：秒杀服务里 `seckill:sku:` 这个 hash 是**不设过期时间**的，
         *    场次结束后 key 还在，随机码也还在。不判断结束时间的话，
         *    已经结束的场次仍会在详情页显示"秒杀中 + 秒杀价"，用户点进去必然抢不到。
         *    这里是在 setSeckillSkuVo 之前加了 `if (currentTime < endTime)`。
         */
        CompletableFuture<Void> seckillFuture = infoFuture.thenAcceptAsync(res -> {
            try {
                R skuSeckilInfo = seckillFeignService.getSkuSeckilInfo(skuId);
                if (skuSeckilInfo.getCode() == 0) {
                    SeckillSkuVo seckillSkuVo = skuSeckilInfo.getData(new TypeReference<SeckillSkuVo>() {});
                    // 数据为空、或场次已经结束，都按"不参加秒杀"处理
                    long currentTime = System.currentTimeMillis();
                    if (seckillSkuVo != null
                            && seckillSkuVo.getEndTime() != null
                            && currentTime < seckillSkuVo.getEndTime()) {
                        vo.setSeckillSkuVo(seckillSkuVo);
                    }
                }
            } catch (Exception e) {
                System.out.println("查询秒杀信息失败，降级为不参加秒杀：skuId=" + skuId + "，原因=" + e.getMessage());
            }
        }, executor);


        CompletableFuture.allOf(saleAtrFuture, descFuture, baseAttrFuture, imageFuture, seckillFuture).get();

        return vo;
    }

    /**
     * 设置单个 SKU 是否包邮
     *
     * <p>只 set free_shipping 一列：updateById(整实体) 会把前端没传的字段刷成 null。
     */
    @Override
    public void updateFreeShipping(Long skuId, Integer freeShipping) {
        if (skuId == null) {
            throw new IllegalArgumentException("skuId 不能为空");
        }
        if (freeShipping == null || (freeShipping != 0 && freeShipping != 1)) {
            throw new IllegalArgumentException("freeShipping 只能是 1(包邮) 或 0(不包邮)");
        }

        this.update(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SkuInfoEntity>()
                .eq(SkuInfoEntity::getSkuId, skuId)
                .set(SkuInfoEntity::getFreeShipping, freeShipping));
    }
}