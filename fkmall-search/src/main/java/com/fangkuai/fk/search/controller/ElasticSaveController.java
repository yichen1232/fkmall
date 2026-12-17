package com.fangkuai.fk.search.controller;

import com.fangkuai.common.es.SkuEsModel;
import com.fangkuai.fk.search.service.ProductIndexService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * 检索服务对外接口
 *
 * <p>这里只放「商品上架」需要的那一个写入口，检索查询接口（/search）后面单开。
 * 微服务内部接口约定：返回业务数据本身，不套 R( code/msg )。
 *
 * @author fk
 */
@Slf4j
@RestController
@RequestMapping("/search/save")
@RequiredArgsConstructor
public class ElasticSaveController {

    private final ProductIndexService productIndexService;


    @PostMapping("/product")
    public Boolean productStatusUp(@RequestBody List<SkuEsModel> skuEsModels) {
        if (CollectionUtils.isEmpty(skuEsModels)) {
            return true;
        }
        try {
            return productIndexService.productStatusUp(skuEsModels);
        } catch (IOException e) {
            // ES 连不上 / 写失败：返回 false 让调用方走「失败分支」，
            // 而不是抛 500 变成 FeignException 直接把上架接口打挂
            log.error("商品上架写入 ES 失败", e);
            return false;
        }
    }
}
