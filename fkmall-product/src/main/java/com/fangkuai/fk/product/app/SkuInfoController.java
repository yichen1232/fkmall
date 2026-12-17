package com.fangkuai.fk.product.app;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.product.entity.SkuInfoEntity;
import com.fangkuai.fk.product.service.SkuInfoService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * sku信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@RestController
@RequestMapping("product/skuinfo")
public class SkuInfoController {
    @Autowired
    private SkuInfoService skuInfoService;

    /**
     * 根据 skuId 查商品最新价格（购物车 / 订单确认页远程调用）
     *
     * 改之前是这样，有三个坑：
     *   @GetMapping("{skuId}/price")
     *   public R getSkusPrice(Long[] skuIds) { ... getById(skuIds) ... }
     *   1) 路径声明了 {skuId}，参数却叫 skuIds 而且没有 @PathVariable
     *      → 参数被当成查询参数，URL 里的 skuId 根本进不来，值为 null；
     *   2) getById 的形参是 Serializable，而 Long[] 恰好实现了 Serializable，
     *      所以 getById(skuIds) 编译完全不报错，运行期才炸成
     *      WHERE sku_id = [Ljava.lang.Long;@1a2b3c；
     *   3) 商品不存在 / 没定价时 byId.getPrice() 直接 NPE。
     *
     * 价格用 toString() 以字符串返回是刻意的：R 本质是 HashMap<String,Object>，
     * 数字序列化后 feign 那头会反序列化成 Double，再 new BigDecimal(Double) 会出现
     * 1234.56 → 1234.5599999999999 这种精度脏值。
     * 走字符串再 new BigDecimal(String) 才是精确的（调用方见购物车的 getCurrentUserCartItems）。
     */
    @GetMapping("/{skuId}/price")
    public R getSkusPrice(@PathVariable("skuId") Long skuId) {
        SkuInfoEntity skuInfo = skuInfoService.getById(skuId);
        if (skuInfo == null) {
            return R.error("商品不存在，skuId=" + skuId);
        }
        if (skuInfo.getPrice() == null) {
            return R.error("商品未设置价格，skuId=" + skuId);
        }
        return R.ok().setData(skuInfo.getPrice().toString());
    }

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("product:skuinfo:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = skuInfoService.queryPageByCondition(params);

        return R.ok().put("page", page);
    }

    /**
     * 设置单个 SKU 是否包邮（商品管理 SKU 列表上的开关）
     *
     * <p>POST /product/skuinfo/{skuId}/free-shipping?freeShipping=1
     *
     * <p>包邮是 SKU 级的：一行一个 SKU，切哪行只影响哪行。
     * （商品列表页 spuinfo.vue 的 SPU 开关会批量刷它下面所有 SKU，两处口径一致）
     */
    @PostMapping("/{skuId}/free-shipping")
    public R updateFreeShipping(@PathVariable("skuId") Long skuId,
                                @RequestParam("freeShipping") Integer freeShipping) {
        skuInfoService.updateFreeShipping(skuId, freeShipping);

        return R.ok();
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{skuId}")
    //@RequiresPermissions("product:skuinfo:info")
    public R info(@PathVariable("skuId") Long skuId){
		SkuInfoEntity skuInfo = skuInfoService.getById(skuId);

        return R.ok().put("skuInfo", skuInfo);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("product:skuinfo:save")
    public R save(@RequestBody SkuInfoEntity skuInfo){
		skuInfoService.save(skuInfo);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("product:skuinfo:update")
    public R update(@RequestBody SkuInfoEntity skuInfo){
		skuInfoService.updateById(skuInfo);

        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("product:skuinfo:delete")
    public R delete(@RequestBody Long[] skuIds){
		skuInfoService.removeByIds(Arrays.asList(skuIds));

        return R.ok();
    }

}
