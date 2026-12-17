package com.fangkuai.fk.search.constant;

/**
 * 检索服务常量
 *
 * <p>这些字符串原本是直接写死在代码里的（"product"、"16"），
 * 本项目统一收口到常量类，后面改索引名/页大小只改一处。
 *
 * @author fk
 */
public class EsConstant {

    /** 商品索引名，对应 Kibana 里 PUT product 的索引 */
    public static final String PRODUCT_INDEX = "product";

    /** 检索页大小（16，一个 4x4 的商品网格） */
    public static final Integer PRODUCT_PAGE_SIZE = 16;

    private EsConstant() {
    }
}
