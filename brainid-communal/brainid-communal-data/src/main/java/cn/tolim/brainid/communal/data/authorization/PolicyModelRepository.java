package cn.tolim.brainid.communal.data.authorization;

import java.util.List;

public interface PolicyModelRepository {

    List<PolicyModel> list(String instId, int limit, int offset);

    long count(String instId);

    PolicyModel findById(String instId, String id);

    PolicyModel findDefault(String instId);

    PolicyModel findEnabledDefault(String instId);

    PolicyModel insert(String instId, String name, String modelText, int status,
                       boolean isDefault, String createdBy);

    boolean update(String instId, String id, String name, String modelText, int status,
                   boolean isDefault, String modifiedBy);

    boolean delete(String instId, String id);
}