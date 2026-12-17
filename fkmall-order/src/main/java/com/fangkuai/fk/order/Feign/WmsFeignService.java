package com.fangkuai.fk.order.Feign;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.order.vo.SkuStockVo;
import com.fangkuai.fk.order.vo.WareSkuLockVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient("fkmall-ware")
public interface WmsFeignService {

    /**
     * 查询这批 sku 是否有库存
     *
     * 三处必须和 ware 的 WareSkuController 严格对齐，否则调用必挂：
     *   1) 路径大小写：ware 是 @PostMapping("/hasStock")，类上是 @RequestMapping("ware/waresku")，
     *      所以完整路径是 /ware/waresku/hasStock —— 写成 hasstock 会 404（Spring 路径区分大小写）；
     *   2) 传参：ware 用的是 @RequestBody List<Long>，所以这里也必须是 @RequestBody，
     *      用 @RequestParam 发的是 query string，ware 收不到参数会报 400；
     *   3) 返回值：ware 这个方法直接返回 List<SkuHasStockVo>，没有 R 包一层，
     *      所以这里也直接收 List，不能再 getData()。
     *      （字段名 skuId / hasStock 和 order 的 SkuStockVo 完全一致，可以直接反序列化过来）
     */
    @PostMapping("/ware/waresku/hasStock")
    List<SkuStockVo> getSkusHasStock(@RequestBody List<Long> skuIds);

    @GetMapping("ware/wareinfo/fare")
    R getFare(@RequestParam("addrId") Long addrId);

    @PostMapping("/ware/waresku/lock/order")
    public R orderLockStock(@RequestBody WareSkuLockVo vo);
}
