package cn.tolim.brainid.protocol.cas.service;

import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;

public interface CasServiceCatalog {

    boolean isRegistered(CasServiceUrl service);
}