package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface OrgDomainRepository {

    List<OrgDomain> list(String instId, String orgId, int limit, int offset);

    long count(String instId, String orgId);

    OrgDomain findById(String instId, String id);

    OrgDomain findByDomain(String instId, String domain);

    List<OrgDomain> findByOrg(String instId, String orgId);

    OrgDomain insert(String instId, String orgId, String domain, String createdBy);

    OrgDomain updateVerified(String instId, String id, boolean verified);

    boolean delete(String instId, String id);
}