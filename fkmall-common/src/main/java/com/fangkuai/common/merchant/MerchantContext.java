package com.fangkuai.common.merchant;

/**
 * 商户上下文
 *
 * <p>由 {@link MerchantHeaderFilter} 从网关注入的 {@code X-Merchant-Id} 请求头里取出商户 id，
 * 放进当前线程，供 MyBatis-Plus 多租户插件（{@link MerchantTenantLineHandler}）拼接过滤条件。</p>
 *
 * <p>约定：<b>值存在 = 商户账号在访问，只查自己的数据；值不存在 = 平台账号或前台请求，不加任何条件</b>。
 * 超级管理员之所以"全都能看到"，就是因为网关不会给它注入这个头。</p>
 *
 * @author fk
 */
public final class MerchantContext {

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();

    private MerchantContext() {
    }

    public static void set(Long merchantId) {
        HOLDER.set(merchantId);
    }

    public static Long get() {
        return HOLDER.get();
    }

    /**
     * 当前请求是否处于"商户视角"。false 时所有商户隔离逻辑都会跳过。
     */
    public static boolean isPresent() {
        return HOLDER.get() != null;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
