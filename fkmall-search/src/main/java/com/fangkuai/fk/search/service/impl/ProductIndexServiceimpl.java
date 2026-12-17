package com.fangkuai.fk.search.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import com.fangkuai.common.es.SkuEsModel;
import com.fangkuai.fk.search.constant.EsConstant;
import com.fangkuai.fk.search.service.ProductIndexService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * product 索引维护（建索引 + 批量写入）
 *
 * <p>mapping 单独放在 {@code resources/es/product-mapping.json}，好处是：
 * 同一份 JSON 既能给这里建索引，也能直接粘到 Kibana Dev Tools 里调试，不会出现
 * 「代码里一套 mapping、Kibana 里另一套」的漂移。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductIndexServiceimpl implements ProductIndexService {

    private final ElasticsearchClient esClient;


    public boolean ensureIndex() throws IOException {
        if (esClient.indices().exists(e -> e.index(EsConstant.PRODUCT_INDEX)).value()) {
            return false;
        }
        String mapping = readMapping();
        esClient.indices().create(CreateIndexRequest.of(c -> c.index(EsConstant.PRODUCT_INDEX)
                .withJson(new StringReader(mapping))));
        log.info("已创建索引 [{}]", EsConstant.PRODUCT_INDEX);
        return true;
    }


    @Override
    public Boolean productStatusUp(List<SkuEsModel> skuEsModels) throws IOException {
        if (skuEsModels == null || skuEsModels.isEmpty()) {
            return true;
        }
        ensureIndex();

        BulkRequest.Builder builder = new BulkRequest.Builder();
        for (SkuEsModel model : skuEsModels) {
            builder.operations(op -> op.index(idx -> idx
                    .index(EsConstant.PRODUCT_INDEX)
                    .id(String.valueOf(model.getSkuId()))
                    .document(model)));
        }

        BulkResponse response = esClient.bulk(builder.build());
        if (response.errors()) {
            response.items().stream()
                    .filter(item -> item.error() != null)
                    .forEach(item -> log.error("文档写入失败 id={}，原因={}", item.id(), item.error().reason()));
            return false;
        }
        log.info("商品上架写入 ES 成功，共 {} 条", skuEsModels.size());
        return true;
    }

    private String readMapping() throws IOException {
        try (InputStream in = new ClassPathResource("es/product-mapping.json").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
