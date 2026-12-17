package com.fangkuai.common.merchant;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 需要按商户隔离的业务表清单。
 *
 * <p>加一张新表进隔离范围要同时做两件事，缺一不可：</p>
 * <ol>
 *   <li>给该表加 {@code merchant_id bigint null} 列（见 {@code fkmall/RuoYi/sql/mall_merchant.sql}）；</li>
 *   <li>把表名加进下面的集合，然后重启对应微服务。</li>
 * </ol>
 *
 * <p>注意：<b>只把"每个商户各自一份数据"的表放进来</b>。
 * 品牌、分类、属性这些平台级字典表不能加，否则商户会看不到平台维护的基础数据。</p>
 *
 * @author fk
 */
public final class MerchantTables {

    /**
     * 默认隔离范围：商品（SPU/SKU）。
     *
     * <p>{@code oms_order}、{@code wms_ware_sku} 等表需要在"下单/入库"环节写入 merchant_id 之后再加进来，
     * 否则商户看到的是一片空数据。</p>
     */
    public static final Set<String> DEFAULT = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("pms_spu_info", "pms_sku_info")));

    private MerchantTables() {
    }
}
