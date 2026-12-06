package cn.tolim.brainid.mgpt.upstream;

import java.util.List;

public interface UpstreamOidcIdpRepository {

    long count(String instId);

    List<UpstreamOidcIdp> page(String instId, int offset, int limit);

    UpstreamOidcIdp find(String instId, String id);

    UpstreamOidcIdp insert(UpstreamOidcIdp idp);

    UpstreamOidcIdp update(UpstreamOidcIdp idp);

    boolean delete(String instId, String id);
}