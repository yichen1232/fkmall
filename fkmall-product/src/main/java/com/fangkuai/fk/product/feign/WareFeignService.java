package com.fangkuai.fk.product.feign;

import com.fangkuai.common.to.SkuHasStockVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;


@FeignClient("fkmall-ware")
public interface WareFeignService {

    /**
     * 批量查询 SKU 是否有库存
     *
     * @param skuIds SKU ID 列表
     * @return 与入参一一对应的库存标记
     */
    @PostMapping("/ware/waresku/hasStock")
    List<SkuHasStockVo> getSkusHasStock(@RequestBody List<Long> skuIds);
}
