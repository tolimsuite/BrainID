package cn.tolim.brainid.protocol.cas;

import java.util.LinkedHashSet;
import java.util.Set;

import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;

public final class FakeCasServiceCatalog implements CasServiceCatalog {

    private final Set<String> services = new LinkedHashSet<>();

    public void register(String serviceUrl) {
        services.add(serviceUrl);
    }

    @Override
    public boolean isRegistered(CasServiceUrl service) {
        return services.contains(service.uri().toString());
    }
}