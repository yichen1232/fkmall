package com.fangkuai.fk.search.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.ChildScoreMode;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.es.SkuEsModel;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.search.constant.EsConstant;
import com.fangkuai.fk.search.feign.ProductFeignService;
import com.fangkuai.fk.search.service.MallSearchService;
import com.fangkuai.fk.search.vo.AttrResponseVo;
import com.fangkuai.fk.search.vo.SearchParam;
import com.fangkuai.fk.search.vo.SearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 检索服务核心实现
 *
 * <p>整体流程分三段：
 * buildSearchRequest（根据页面参数动态拼 DSL）-> client.search（执行）-> buildSearchResult（把响应搬进 SearchResult）。
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MallSearchServiceimpl implements MallSearchService {

    /**
     * 检索页地址。
     *
     * <p>用相对路径而不是 {@code https://search.fkmall.work/list.html}：
     * 检索页本身就挂在 search.fkmall.work 下，相对路径一样能跳，还不会把域名写死进代码
     * （默认写死的是 https://search.fkmall.work）。
     */
    private static final String SEARCH_PAGE_PATH = "/list.html?";

    private final ElasticsearchClient client;

    private final ProductFeignService productFeignService;


    @Override
    public SearchResult search(SearchParam param) {

        //1、动态构建出查询需要的 DSL
        SearchRequest request = buildSearchRequest(param);

        try {
            //2、执行检索请求；第二个参数是「文档类型」，不是 RequestOptions
            SearchResponse<SkuEsModel> response = client.search(request, SkuEsModel.class);

            //3、分析响应数据，封装成页面需要的结构
            return buildSearchResult(response, param);
        } catch (IOException | ElasticsearchException e) {
            //两类失败都在这里兜住：
            //  IOException（含 TransportException）—— ES 连不上、超时
            //  ElasticsearchException（RuntimeException）—— DSL 不合法，ES 返回 400
            //返回「字段都有默认值」的空结果，让页面正常渲染，不要把 500 抛给浏览器
            //注意不能直接 new SearchResult()：pageNum / totalPages 为 null 时，
            //list.html 里的 ${result.pageNum>1} 会抛异常，页面照样 500
            log.error("检索请求执行失败，param={}", param, e);
            return emptyResult();
        }
    }


    /** 空结果：所有字段都给默认值，保证 list.html 里任何 ${result.xxx} 表达式都不会抛异常 */
    private static SearchResult emptyResult() {
        SearchResult result = new SearchResult();
        result.setProduct(new ArrayList<>());
        result.setBrands(new ArrayList<>());
        result.setCatalogs(new ArrayList<>());
        result.setAttrs(new ArrayList<>());
        result.setNavs(new ArrayList<>());
        result.setPageNavs(new ArrayList<>());
        result.setPageNum(1);
        result.setTotal(0L);
        result.setTotalPages(0);
        return result;
    }


    /**
     * 准备检索请求：模糊匹配 + 过滤（分类、品牌、属性、价格、有货）+ 排序 + 分页 + 高亮 + 聚合
     *
     * <p>{@code SearchSourceBuilder} 的构建。
     */
    private SearchRequest buildSearchRequest(SearchParam param) {

        //1、bool 查询
        BoolQuery.Builder boolQuery = new BoolQuery.Builder();

        //1.1 must：全文检索。只有传了 keyword 才加，否则就是「全量浏览」
        if (StringUtils.hasText(param.getKeyword())) {
            boolQuery.must(m -> m.match(t -> t.field("skuTitle").query(param.getKeyword())));
        }

        //1.2 filter：分类。filter 不参与打分，比 must 更适合做筛选
        if (param.getCatalog3Id() != null) {
            boolQuery.filter(f -> f.term(t -> t.field("catalogId").value(param.getCatalog3Id())));
        }

        //1.3 filter：品牌，可以多选
        if (param.getBrandId() != null && !param.getBrandId().isEmpty()) {
            List<FieldValue> brandValues = param.getBrandId().stream()
                    .map(FieldValue::of)
                    .collect(Collectors.toList());
            boolQuery.filter(f -> f.terms(t -> t.field("brandId").terms(tv -> tv.value(brandValues))));
        }

        //1.4 filter：属性。页面传过来形如 attrs=1_5寸:8寸&2_16G:8G
        if (param.getAttrs() != null && !param.getAttrs().isEmpty()) {
            for (String attr : param.getAttrs()) {
                // 直接 s[0] / s[1] 的话，参数一旦不合法就 ArrayIndexOutOfBoundsException，整页 500
                String[] pair = attr.split("_");
                if (pair.length < 2) {
                    log.warn("属性筛选参数格式不正确，已跳过：{}", attr);
                    continue;
                }
                String attrId = pair[0];
                String[] attrValues = pair[1].split(":");

                //attrs 是 nested 类型，必须用 nested 查询，否则 attrId 和 attrValue 会跨文档匹配
                BoolQuery nestedBool = new BoolQuery.Builder()
                        .must(m -> m.term(t -> t.field("attrs.attrId").value(attrId)))
                        .must(m -> m.terms(t -> t.field("attrs.attrValue").terms(tv -> tv.value(
                                Arrays.stream(attrValues).map(FieldValue::of).collect(Collectors.toList())))))
                        .build();
                boolQuery.filter(f -> f.nested(n -> n.path("attrs")
                        .query(q -> q.bool(nestedBool))
                        .scoreMode(ChildScoreMode.None)));
            }
        }

        //1.5 filter：是否有货。页面传 1/0，索引里是 boolean
        if (param.getHasStock() != null) {
            boolQuery.filter(f -> f.term(t -> t.field("hasStock").value(param.getHasStock() == 1)));
        }

        //1.6 filter：价格区间。页面传「1_500」「_500」「500_」三种形式
        if (StringUtils.hasText(param.getSkuPrice())) {
            // 用 limit=-1 保证 "_500" 也能拆成 ["", "500"]，而不是被拆成 ["500"]
            String[] price = param.getSkuPrice().split("_", -1);
            String min = price[0];
            String max = price.length > 1 ? price[1] : "";
            // 两边都是空（比如手工敲了 ?skuPrice=_ ）时不能下发 range 查询，
            // 一个没有上下界的 range 会被 ES 判成非法 DSL 直接 400
            if (StringUtils.hasText(min) || StringUtils.hasText(max)) {
                boolQuery.filter(f -> f.range(r -> {
                    r.field("skuPrice");
                    if (StringUtils.hasText(min)) {
                        r.gte(JsonData.of(min));
                    }
                    if (StringUtils.hasText(max)) {
                        r.lte(JsonData.of(max));
                    }
                    return r;
                }));
            }
        }

        int pageNum = normalizePageNum(param.getPageNum());

        SearchRequest.Builder builder = new SearchRequest.Builder()
                .index(EsConstant.PRODUCT_INDEX)
                .query(q -> q.bool(boolQuery.build()))
                //分页：from 是偏移量，不是页码
                .from((pageNum - 1) * EsConstant.PRODUCT_PAGE_SIZE)
                .size(EsConstant.PRODUCT_PAGE_SIZE)
                //默认只统计到 10000 条（relation=gte），显式打开才能拿到真实总数，分页才准
                .trackTotalHits(t -> t.enabled(true));

        //2、排序。页面传 sort=hotScore_desc / skuPrice_asc
        if (StringUtils.hasText(param.getSort())) {
            String[] sort = param.getSort().split("_");
            if (sort.length != 2) {
                log.warn("排序参数格式不正确，已忽略：{}", param.getSort());
            } else {
                SortOrder order = "asc".equalsIgnoreCase(sort[1]) ? SortOrder.Asc : SortOrder.Desc;
                builder.sort(SortOptions.of(so -> so.field(fs -> fs.field(sort[0]).order(order))));
            }
        }

        //3、高亮。只有按关键字检索时才需要，否则没有词可高亮
        if (StringUtils.hasText(param.getKeyword())) {
            builder.highlight(h -> h.fields("skuTitle", hf -> hf
                    .preTags("<b style='color:red'>")
                    .postTags("</b>")));
        }

        //4、聚合分析：品牌 / 分类 / 属性，用来渲染检索页左侧和顶部的筛选条件
        return builder
                //4.1 品牌：brandId 是 long -> 结果取 lterms；再按品牌名、品牌图各做一次 size=1 的子聚合
                .aggregations("brand_agg", a -> a
                        .terms(t -> t.field("brandId").size(50))
                        .aggregations("brand_name_agg", sa -> sa.terms(t -> t.field("brandName").size(1)))
                        .aggregations("brand_img_agg", sa -> sa.terms(t -> t.field("brandImg").size(1))))
                //4.2 分类：同上，顺带把分类名带出来
                .aggregations("catalog_agg", a -> a
                        .terms(t -> t.field("catalogId").size(20))
                        .aggregations("catalog_name_agg", sa -> sa.terms(t -> t.field("catalogName").size(1))))
                //4.3 属性：attrs 是 nested，必须先 nested 聚合再按 attrId 聚合，否则属性名和属性值会串
                .aggregations("attr_agg", a -> a
                        .nested(n -> n.path("attrs"))
                        .aggregations("attr_id_agg", i -> i
                                .terms(t -> t.field("attrs.attrId"))
                                .aggregations("attr_name_agg", sa -> sa.terms(t -> t.field("attrs.attrName").size(1)))
                                .aggregations("attr_value_agg", sa -> sa.terms(t -> t.field("attrs.attrValue").size(50)))))
                .build();
    }


    /**
     * 构建结果数据：商品 + 品牌/分类/属性 + 分页 + 面包屑
     *
     * <p>{@code buildSearchResult(SearchResponse, SearchParam)} 的实现。
     */
    private SearchResult buildSearchResult(SearchResponse<SkuEsModel> response, SearchParam param) {

        SearchResult result = new SearchResult();

        //1、返回的当前页商品
        List<SkuEsModel> products = new ArrayList<>();
        for (Hit<SkuEsModel> hit : response.hits().hits()) {
            //source() 就是反序列化好的 SkuEsModel，不用再 getSourceAsString + JSON.parseObject
            SkuEsModel esModel = hit.source();
            if (esModel == null) {
                continue;
            }
            //按关键字检索时用高亮片段替换标题；没有高亮片段就保留原文
            //（直接 getFragments()[0] 的话，没有高亮就会 NPE）
            if (StringUtils.hasText(param.getKeyword())) {
                List<String> fragments = hit.highlight().get("skuTitle");
                if (fragments != null && !fragments.isEmpty()) {
                    esModel.setSkuTitle(fragments.get(0));
                }
            }
            products.add(esModel);
        }
        result.setProduct(products);

        //2、当前结果涉及到的属性（nested 聚合：attr_agg -> attr_id_agg -> name/value）
        List<SearchResult.AttrVo> attrVos = new ArrayList<>();
        Aggregate attrAgg = response.aggregations().get("attr_agg");
        if (attrAgg != null && attrAgg.isNested()) {
            Aggregate attrIdAgg = attrAgg.nested().aggregations().get("attr_id_agg");
            if (attrIdAgg != null && attrIdAgg.isLterms()) {
                for (LongTermsBucket bucket : attrIdAgg.lterms().buckets().array()) {
                    SearchResult.AttrVo attrVo = new SearchResult.AttrVo();
                    attrVo.setAttrId(bucket.key());
                    attrVo.setAttrName(firstStringKey(bucket.aggregations().get("attr_name_agg")));
                    attrVo.setAttrValue(stringKeys(bucket.aggregations().get("attr_value_agg")));
                    attrVos.add(attrVo);
                }
            }
        }
        result.setAttrs(attrVos);

        //3、当前结果涉及到的品牌
        List<SearchResult.BrandVo> brandVos = new ArrayList<>();
        Aggregate brandAgg = response.aggregations().get("brand_agg");
        if (brandAgg != null && brandAgg.isLterms()) {
            for (LongTermsBucket bucket : brandAgg.lterms().buckets().array()) {
                SearchResult.BrandVo brandVo = new SearchResult.BrandVo();
                brandVo.setBrandId(bucket.key());
                brandVo.setBrandName(firstStringKey(bucket.aggregations().get("brand_name_agg")));
                brandVo.setBrandImg(firstStringKey(bucket.aggregations().get("brand_img_agg")));
                brandVos.add(brandVo);
            }
        }
        result.setBrands(brandVos);

        //4、当前结果涉及到的分类
        List<SearchResult.CatalogVo> catalogVos = new ArrayList<>();
        Aggregate catalogAgg = response.aggregations().get("catalog_agg");
        if (catalogAgg != null && catalogAgg.isLterms()) {
            for (LongTermsBucket bucket : catalogAgg.lterms().buckets().array()) {
                SearchResult.CatalogVo catalogVo = new SearchResult.CatalogVo();
                catalogVo.setCatalogId(bucket.key());
                catalogVo.setCatalogName(firstStringKey(bucket.aggregations().get("catalog_name_agg")));
                catalogVos.add(catalogVo);
            }
        }
        result.setCatalogs(catalogVos);

        //5、分页信息
        long total = response.hits().total() == null ? 0L : response.hits().total().value();
        int totalPages = (int) Math.ceil(total / (double) EsConstant.PRODUCT_PAGE_SIZE);

        result.setPageNum(normalizePageNum(param.getPageNum()));
        result.setTotal(total);
        result.setTotalPages(totalPages);

        List<Integer> pageNavs = new ArrayList<>(totalPages);
        for (int i = 1; i <= totalPages; i++) {
            pageNavs.add(i);
        }
        result.setPageNavs(pageNavs);

        //6、面包屑导航
        result.setNavs(buildNavs(param));

        return result;
    }


    /**
     * 面包屑导航：把「当前生效的筛选条件」列出来，点 × 就取消这一条
     *
     * <p>页面传的是 attrs=1_5寸:8寸（只有 id 和值），属性名要远程问商品服务。
     */
    private List<SearchResult.NavVo> buildNavs(SearchParam param) {

        List<SearchResult.NavVo> navs = new ArrayList<>();
        if (param.getAttrs() == null || param.getAttrs().isEmpty()) {
            return navs;
        }

        for (String attr : param.getAttrs()) {
            String[] pair = attr.split("_");
            if (pair.length < 2) {
                continue;
            }
            SearchResult.NavVo navVo = new SearchResult.NavVo();
            navVo.setNavValue(pair[1]);
            navVo.setNavName(getAttrName(pair[0]));
            // 取消这个属性后要跳回的地址：原始查询串去掉当前这个 attrs 参数
            navVo.setLink(SEARCH_PAGE_PATH + removeParam(param.get_queryString(), "attrs", attr));
            navs.add(navVo);
        }
        return navs;
    }

    /**
     * 远程取属性名，取不到就退化成 attrId
     *
     * <p>没有 try/catch 的话，商品服务一挂检索页就整页 500；面包屑不该有这么大的杀伤力。
     */
    private String getAttrName(String attrId) {
        try {
            R r = productFeignService.attrInfo(Long.parseLong(attrId));
            if (r != null && Integer.valueOf(0).equals(r.getCode())) {
                AttrResponseVo data = r.getData("attr", new TypeReference<AttrResponseVo>() { });
                if (data != null && StringUtils.hasText(data.getAttrName())) {
                    return data.getAttrName();
                }
            }
        } catch (Exception e) {
            log.warn("远程获取属性名失败，attrId={}", attrId, e);
        }
        return attrId;
    }

    /**
     * 从原始查询串里去掉指定参数
     *
     * <p>直接 {@code queryString.replace("&attrs=" + attr, "")} 的做法：
     * 当 attrs 是第一个参数（queryString 以 attrs= 开头）时就删不掉。
     * 这里按 & 拆开逐项比对，跟参数位置无关；同时兼容浏览器传来的 URL 编码形式。
     */
    private String removeParam(String queryString, String name, String value) {
        if (!StringUtils.hasText(queryString)) {
            return "";
        }
        String raw = name + "=" + value;
        String encoded = name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8);
        return Arrays.stream(queryString.split("&"))
                .filter(item -> !item.equals(raw) && !item.equalsIgnoreCase(encoded))
                .collect(Collectors.joining("&"));
    }

    /** 页码兜底：页面没传或是 0/负数时按第 1 页处理，否则 from 会算成负数，ES 直接报错 */
    private static int normalizePageNum(Integer pageNum) {
        return (pageNum == null || pageNum < 1) ? 1 : pageNum;
    }

    /** 取 sterms 聚合里的第一个 key（品牌名、品牌图、分类名都是「每桶一条」的子聚合） */
    private static String firstStringKey(Aggregate aggregate) {
        if (aggregate == null || !aggregate.isSterms()) {
            return null;
        }
        List<StringTermsBucket> buckets = aggregate.sterms().buckets().array();
        return buckets.isEmpty() ? null : buckets.get(0).key().stringValue();
    }

    /** 取 sterms 聚合里的所有 key（属性值） */
    private static List<String> stringKeys(Aggregate aggregate) {
        if (aggregate == null || !aggregate.isSterms()) {
            return new ArrayList<>();
        }
        return aggregate.sterms().buckets().array().stream()
                .map(bucket -> bucket.key().stringValue())
                .collect(Collectors.toList());
    }
}
