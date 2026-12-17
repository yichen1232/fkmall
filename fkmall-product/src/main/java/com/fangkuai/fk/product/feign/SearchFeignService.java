package com.fangkuai.fk.product.feign;

import com.fangkuai.common.es.SkuEsModel;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 检索服务远程调用：商品上架时把 SKU 数据写入 ES
 *
 * <p>为什么由 product 调 search 而不是 product 直接操作 ES：
 * 让 ES 客户端、mapping、分词规则的维护都收敛在检索服务内部，
 * 商品服务不需要引入 ES 依赖，也不用关心 ES 装在哪。
 *
 * @author fk
 */
@FeignClient("fkmall-search")
public interface SearchFeignService {


    @PostMapping("/search/save/product")
    Boolean productStatusUp(@RequestBody List<SkuEsModel> skuEsModels);
}
