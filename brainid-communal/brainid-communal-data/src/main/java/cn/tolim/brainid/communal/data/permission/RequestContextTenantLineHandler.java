package cn.tolim.brainid.communal.data.permission;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;

public final class RequestContextTenantLineHandler implements TenantLineHandler {

    private final Set<String> tenantTables;

    public RequestContextTenantLineHandler(Collection<String> tenantTables) {
        this.tenantTables = Set.copyOf(tenantTables);
    }

    @Override
    public Expression getTenantId() {
        String tenantId = RequestContexts.current()
                .map(RequestContext::tenantId)
                .orElseThrow(() -> new IllegalStateException(
                        "brainid.data.permission tenant tables require a tenant id but the request context has none"));
        return new StringValue(tenantId);
    }

    @Override
    public boolean ignoreTable(String tableName) {
        return !tenantTables.contains(tableName.toLowerCase(Locale.ROOT));
    }
}