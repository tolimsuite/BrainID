package cn.tolim.brainid.communal.data.authorization;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

class InMemoryPolicyModelRepository implements PolicyModelRepository {

    private final List<PolicyModel> models = new ArrayList<>();

    void add(PolicyModel model) {
        models.add(model);
    }

    @Override
    public List<PolicyModel> list(String instId, int limit, int offset) {
        return of(instId).stream().skip(offset).limit(limit).toList();
    }

    @Override
    public long count(String instId) {
        return of(instId).size();
    }

    @Override
    public PolicyModel findById(String instId, String id) {
        return of(instId).stream()
                .filter(model -> model.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    @Override
    public PolicyModel findDefault(String instId) {
        return of(instId).stream()
                .filter(PolicyModel::isDefault)
                .findFirst()
                .orElse(null);
    }

    @Override
    public PolicyModel findEnabledDefault(String instId) {
        return of(instId).stream()
                .filter(model -> model.isDefault() && model.status() == PolicyModel.STATUS_ENABLED)
                .findFirst()
                .orElse(null);
    }

    @Override
    public PolicyModel insert(String instId, String name, String modelText, int status,
                              boolean isDefault, String createdBy) {
        PolicyModel model = new PolicyModel(UUID.randomUUID().toString(), instId, name,
                modelText, status, isDefault, createdBy, null, null, null);
        models.add(model);
        return model;
    }

    @Override
    public boolean update(String instId, String id, String name, String modelText, int status,
                          boolean isDefault, String modifiedBy) {
        PolicyModel existing = findById(instId, id);
        if (existing == null) {
            return false;
        }
        models.remove(existing);
        models.add(new PolicyModel(id, instId, name, modelText, status, isDefault,
                existing.createdBy(), existing.createdDate(), modifiedBy, null));
        return true;
    }

    @Override
    public boolean delete(String instId, String id) {
        return models.removeIf(model -> model.instId().equals(instId) && model.id().equals(id));
    }

    private List<PolicyModel> of(String instId) {
        return models.stream().filter(model -> model.instId().equals(instId)).toList();
    }
}