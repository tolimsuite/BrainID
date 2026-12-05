package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface PolicyRepository {

    List<PolicyRule> findByPtype(String instId, String ptype);

    PolicyRule findById(String instId, String id);

    PolicyRule insert(String instId, PolicyDefinition definition, String createdBy);

    boolean delete(String instId, String id);
}