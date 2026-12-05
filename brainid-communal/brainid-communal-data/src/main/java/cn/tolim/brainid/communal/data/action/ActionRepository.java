package cn.tolim.brainid.communal.data.action;

import java.util.List;

public interface ActionRepository {

    List<ActionDefinition> findAll(String instId, String appId, String hookType, Boolean enabled);

    List<ActionDefinition> findEnabled(String instId, String hookType);

    ActionDefinition findById(String instId, String id);

    ActionDefinition insert(String instId, ActionDraft draft, String createdBy);

    ActionDefinition update(String instId, String id, ActionDraft draft);

    boolean delete(String instId, String id);
}