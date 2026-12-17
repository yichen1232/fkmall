package com.fangkuai.fk.product.app;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.fangkuai.fk.product.vo.SpuSaveVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.product.entity.SpuInfoEntity;
import com.fangkuai.fk.product.service.SpuInfoService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * spu信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@RestController
@RequestMapping("product/spuinfo")
public class SpuInfoController {
    @Autowired
    private SpuInfoService spuInfoService;

    @PostMapping("/{spuId}/up")
    public R spuUp(@PathVariable("spuId") Long spuId){
        spuInfoService.up(spuId);
        return R.ok();
    }

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("product:spuinfo:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = spuInfoService.queryPageByCibdition(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("product:spuinfo:info")
    public R info(@PathVariable("id") Long id){
		SpuInfoEntity spuInfo = spuInfoService.getById(id);

        return R.ok().put("spuInfo", spuInfo);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("product:spuinfo:save")
    public R save(@RequestBody SpuSaveVo vo){
//		spuInfoService.save(spuInfo);

        spuInfoService.saveSpuInfo(vo);


        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("product:spuinfo:update")
    public R update(@RequestBody SpuInfoEntity spuInfo){
		spuInfoService.updateById(spuInfo);

        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("product:spuinfo:delete")
    public R delete(@RequestBody Long[] ids){
		spuInfoService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

    @GetMapping("/skuId/{id}")
    public R getSpuInfoBySkuID(@PathVariable("id") Long skuId){
        SpuInfoEntity e = spuInfoService.getSpuInfoBySkuID(skuId);
        return R.ok().setData(e);

    }

    /**
     * 设置是否包邮（商品管理列表的开关）
     *
     * <p>POST /product/spuinfo/{spuId}/free-shipping?freeShipping=1
     *
     * <p>包邮 = 这段运费由商家承担，买家结算时不付。
     */
    @PostMapping("/{spuId}/free-shipping")
    //@RequiresPermissions("product:spuinfo:update")
    public R updateFreeShipping(@PathVariable("spuId") Long spuId,
                                @RequestParam("freeShipping") Integer freeShipping) {
        spuInfoService.updateFreeShipping(spuId, freeShipping);

        return R.ok();
    }

    /**
     * 批量判断一组 SKU 是不是全部包邮
     *
     * <p>GET /product/spuinfo/all-free-shipping?skuIds=11,13
     *
     * <p>下单/结算页用：都包邮 -> 这单运费由商家承担，买家实付里不含运费。
     * 返回 allFreeShipping 和逐个小计 freeShippingMap，前端要展示哪件不包邮就不用再查一次。
     */
    @GetMapping("/all-free-shipping")
    public R allFreeShipping(@RequestParam("skuIds") List<Long> skuIds) {
        Map<Long, Integer> map = spuInfoService.getSkuFreeShipping(skuIds);
        // 空列表按「不包邮」处理，否则 allMatch 空集合恒为 true，运费会被白送掉
        boolean all = !map.isEmpty() && map.values().stream().allMatch(v -> v != null && v == 1);
        return R.ok().put("allFreeShipping", all).put("freeShippingMap", map);
    }

    /**
     * 按 SPU 批量查包邮状态
     *
     * <p>GET /product/spuinfo/free-shipping?spuIds=11,13
     *
     * <p>后台「商品管理（SKU 列表）」用：列表一行是一个 SKU，但包邮开关挂在 SPU 上，
     * 所以先把这一页涉及的 spuId 一次查回来，避免每行都发一次请求。
     */
    @GetMapping("/free-shipping")
    public R freeShipping(@RequestParam("spuIds") List<Long> spuIds) {
        return R.ok().put("freeShippingMap", spuInfoService.getSpuFreeShipping(spuIds));
    }
}
