package com.fangkuai.common.merchant;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;

/**
 * 多租户规则：把 {@code merchant_id = 当前商户} 拼到白名单表上。
 *
 * <p>关键点是 {@link #ignoreTable(String)}：<b>没有商户上下文时一律忽略</b>，
 * 所以前台商城的匿名请求、平台管理员后台请求都不会被加条件 —— 这正是"超级管理员全都能看到"的实现方式。</p>
 *
 * @author fk
 */
public class MerchantTenantLineHandler implements TenantLineHandler {

    /** 隔离列名，所有白名单表都必须是这个名字 */
    private final Set<String> tables;

    public MerchantTenantLineHandler(Collection<String> tables) {
        this.tables = tables.stream().map(t -> t.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    @Override
    public Expression getTenantId() {
        Long merchantId = MerchantContext.get();
        return new LongValue(merchantId == null ? 0L : merchantId);
    }

    @Override
    public String getTenantIdColumn() {
        return "merchant_id";
    }

    @Override
    public boolean ignoreTable(String tableName) {
        if (!MerchantContext.isPresent()) {
            return true;
        }
        return tableName == null || !tables.contains(tableName.toLowerCase(Locale.ROOT));
    }
}
