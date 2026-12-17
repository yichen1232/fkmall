package com.fangkuai.common.merchant;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;

import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;

/**
 * 商户隔离插件（MyBatis-Plus 多租户插件的带闸门版本）。
 *
 * <p>为什么不用原生 {@code TenantLineInnerInterceptor} 直接上：它每次都会用 JSqlParser 解析 SQL，
 * 一旦遇到解析不了的复杂 SQL 就会抛异常。这里在入口处加了闸门 ——
 * <b>没有商户上下文时直接返回，SQL 原样执行</b>，把影响面严格限制在"商户账号访问"的场景。</p>
 *
 * <p>用法（在服务的 MyBatisConfig 里，注意必须加在分页插件<b>之前</b>）：</p>
 * <pre>
 * MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
 * interceptor.addInnerInterceptor(new MerchantTenantLineInterceptor());   // 商户隔离
 * interceptor.addInnerInterceptor(pagination);                            // 再分页
 * </pre>
 *
 * @author fk
 */
public class MerchantTenantLineInterceptor extends TenantLineInnerInterceptor {

    public MerchantTenantLineInterceptor() {
        super(new MerchantTenantLineHandler(MerchantTables.DEFAULT));
    }

    public MerchantTenantLineInterceptor(Collection<String> tables) {
        super(new MerchantTenantLineHandler(tables));
    }

    @Override
    public void beforeQuery(Executor executor, MappedStatement ms, Object parameter, RowBounds rowBounds,
                            ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
        if (!MerchantContext.isPresent()) {
            return;
        }
        super.beforeQuery(executor, ms, parameter, rowBounds, resultHandler, boundSql);
    }

    @Override
    public void beforePrepare(StatementHandler sh, Connection connection, Integer transactionTimeout) {
        if (!MerchantContext.isPresent()) {
            return;
        }
        super.beforePrepare(sh, connection, transactionTimeout);
    }
}
