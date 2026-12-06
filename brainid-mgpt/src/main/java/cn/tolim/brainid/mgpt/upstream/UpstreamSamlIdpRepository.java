package cn.tolim.brainid.mgpt.upstream;

import java.util.List;

public interface UpstreamSamlIdpRepository {

    long count(String instId);

    List<UpstreamSamlIdp> page(String instId, int offset, int size);

    UpstreamSamlIdp find(String instId, String id);

    UpstreamSamlIdp findByEntityId(String instId, String entityId);

    UpstreamSamlIdp insert(UpstreamSamlIdp idp);

    UpstreamSamlIdp update(UpstreamSamlIdp idp);

    boolean delete(String instId, String id);
}