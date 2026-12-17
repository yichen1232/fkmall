package com.fangkuai.fk.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.GetResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.fangkuai.common.es.SkuEsModel;
import com.fangkuai.fk.search.constant.EsConstant;
import com.fangkuai.fk.search.service.ProductIndexService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;

/**
 * ES 整合验证（FkmallSearchApplicationTests）
 *
 * <p>教程写法 → 本项目写法的对应关系：
 * <ul>
 *   <li>{@code new RestHighLevelClient(RestClient.builder(new HttpHost(...)))} → 直接注入 {@link ElasticsearchClient},
 *       连接信息来自 application.yml 的 {@code spring.elasticsearch.uris}</li>
 *   <li>{@code IndexRequest} + {@code XContentType.JSON} → {@code client.index(...)}</li>
 *   <li>{@code SearchRequest} + {@code SearchSourceBuilder} + {@code QueryBuilders} → {@code client.search(lambda, 类型)}</li>
 *   <li>{@code RequestOptions.DEFAULT} → 不再需要，客户端内置</li>
 * </ul>
 *
 * <p>运行前提：ES 必须已启动（docker ps 里 fkmall-es 为 Up），否则这个测试会因连不上而失败。
 * 不想让它影响 {@code mvn install}，可以临时加 {@code @Disabled}。
 *
 * @author fk
 */
@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FkmallSearchApplicationTests {

    /** 索引名统一从常量取，避免和后面写的检索接口不一致 */
    private static final String INDEX = EsConstant.PRODUCT_INDEX;

    @Autowired
    private ElasticsearchClient esClient;

    @Autowired
    private ProductIndexService productIndexService;

    /**
     * 1. 清理旧索引（建索引交给下一个用例：写文档时会走 productStatusUp → 内部 ensureIndex）
     */
    @Test
    @Order(1)
    @DisplayName("1. 清理旧索引")
    void createIndex() throws IOException {
        if (esClient.indices().exists(e -> e.index(INDEX)).value()) {
            esClient.indices().delete(d -> d.index(INDEX));
            System.out.println(">>> 已删除旧索引: " + INDEX);
        }
        System.out.println(">>> 索引已清理，下一步通过上架接口重建: " + INDEX);
    }

    /**
     * 2. 写入一条商品文档（商品上架时要做的批量写入，这里先写单条验证链路）
     */
    @Test
    @Order(2)
    @DisplayName("2. 写入商品文档")
    void saveDocument() throws IOException {
        SkuEsModel model = new SkuEsModel();
        model.setSkuId(1L);
        model.setSpuId(1L);
        model.setSkuPrice(new BigDecimal("4999.00"));
        model.setSkuTitle("方块商城 华为手机 骁龙8 8GB+256GB 曜石黑");
        model.setSkuImg("https://fkmall.oss-cn-hangzhou.aliyuncs.com/sku/1.jpg");
        model.setSaleCount(1000L);
        model.setHasStock(true);
        model.setHotScore(99L);
        model.setBrandId(1L);
        model.setBrandName("华为");
        model.setCatalogId(225L);
        model.setCatalogName("手机通讯");
        model.setAttrs(List.of(
                attr(1L, "内存", "8GB"),
                attr(2L, "存储", "256GB")
        ));

        // 走真实上架入口：productStatusUp 内部会 ensureIndex()（按 product-mapping.json 建索引），再 bulk 写入
        Boolean saved = productIndexService.productStatusUp(List.of(model));
        System.out.println(">>> 写入结果: " + saved + " (index=" + INDEX + ", id=" + model.getSkuId() + ")");
    }

    /**
     * 3. 按 ID 读取，确认能反序列化回 Java 对象（含 nested 的 attrs）
     */
    @Test
    @Order(3)
    @DisplayName("3. 按 ID 查询文档")
    void getDocument() throws IOException {
        GetResponse<SkuEsModel> response = esClient.get(g -> g.index(INDEX).id("1"), SkuEsModel.class);
        System.out.println(">>> 是否存在: " + response.found());
        System.out.println(">>> 文档内容: " + response.source());
    }

    /**
     * 4. 全文检索：IK 分词 + match 查询
     * <p>搜「手机」能命中，说明建索引时的 ik_max_word 生效了。
     */
    @Test
    @Order(4)
    @DisplayName("4. match 全文检索（IK 分词生效验证）")
    void matchSearch() throws IOException {
        SearchResponse<SkuEsModel> response = esClient.search(
                s -> s.index(INDEX).query(q -> q.match(m -> m.field("skuTitle").query("手机"))),
                SkuEsModel.class);

        long total = response.hits().total() == null ? 0 : response.hits().total().value();
        System.out.println(">>> 命中条数: " + total);
        response.hits().hits().forEach(h -> System.out.println(">>> 命中: " + h.source()));
    }

    /**
     * 5. nested 查询：两个属性条件必须命中同一条 nested 文档
     * <p>这是 nested 存在的意义 —— 如果是普通 object 类型，
     * 「内存=8GB」+「存储=256GB」可能命中「内存=256GB, 存储=8GB」的错误组合。
     * <p>这段 JSON 可以直接复制到 Kibana Dev Tools 里跑，效果一致。
     */
    @Test
    @Order(5)
    @DisplayName("5. nested 属性组合查询")
    void nestedSearch() throws IOException {
        String dsl = """
                {
                  "query": {
                    "nested": {
                      "path": "attrs",
                      "query": {
                        "bool": {
                          "filter": [
                            { "term": { "attrs.attrName":  "内存" } },
                            { "term": { "attrs.attrValue": "8GB" } }
                          ]
                        }
                      }
                    }
                  }
                }
                """;

        SearchRequest request = SearchRequest.of(s -> s.index(INDEX).withJson(new StringReader(dsl)));
        SearchResponse<SkuEsModel> response = esClient.search(request, SkuEsModel.class);

        long total = response.hits().total() == null ? 0 : response.hits().total().value();
        System.out.println(">>> nested 命中条数: " + total);
        response.hits().hits().forEach(h -> System.out.println(">>> 命中: " + h.source().getSkuTitle()));
    }

    /** 构造一个 nested 规格属性，省得每处都写三行 setter */
    private static SkuEsModel.Attrs attr(Long attrId, String attrName, String attrValue) {
        SkuEsModel.Attrs attrs = new SkuEsModel.Attrs();
        attrs.setAttrId(attrId);
        attrs.setAttrName(attrName);
        attrs.setAttrValue(attrValue);
        return attrs;
    }
}
