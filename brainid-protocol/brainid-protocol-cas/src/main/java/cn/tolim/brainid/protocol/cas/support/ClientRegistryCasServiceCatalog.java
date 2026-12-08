package cn.tolim.brainid.protocol.cas.support;

import java.util.List;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;

public final class ClientRegistryCasServiceCatalog implements CasServiceCatalog {

    private final ClientRegistry clients;

    public ClientRegistryCasServiceCatalog(ClientRegistry clients) {
        this.clients = clients;
    }

    @Override
    public boolean isRegistered(CasServiceUrl service) {
        String candidate = service.uri().toString();
        return clients.findActiveClients().stream()
                .map(Client::redirectUris)
                .flatMap(List::stream)
                .anyMatch(candidate::equals);
    }
}