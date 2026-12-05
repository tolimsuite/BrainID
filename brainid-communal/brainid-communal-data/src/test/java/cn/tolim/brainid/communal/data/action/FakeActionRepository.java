package cn.tolim.brainid.communal.data.action;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class FakeActionRepository implements ActionRepository {

    private static final Instant CREATED = Instant.parse("2026-01-05T09:00:00Z");

    private final List<ActionDefinition> rows = new ArrayList<>();

    private int inserts;

    void add(ActionDefinition definition) {
        rows.add(definition);
    }

    int inserts() {
        return inserts;
    }

    static ActionDefinition claimMap(String id, String appId, String name, String expression,
                                     boolean enabled, int sortIndex) {
        return new ActionDefinition(id, "inst-1", appId, name, ActionDefinition.HOOK_CLAIM_MAP,
                expression, enabled, sortIndex, null, null, "admin", CREATED);
    }

    static ActionDefinition httpPreToken(String id, String appId, String name, String endpoint,
                                         String secret, boolean enabled, int sortIndex) {
        return new ActionDefinition(id, "inst-1", appId, name,
                ActionDefinition.HOOK_HTTP_PRE_TOKEN, "", enabled, sortIndex, endpoint, secret,
                "admin", CREATED);
    }

    @Override
    public List<ActionDefinition> findAll(String instId, String appId, String hookType,
                                          Boolean enabled) {
        return rows.stream()
                .filter(row -> row.instId().equals(instId))
                .filter(row -> appId == null || appId.equals(row.appId()))
                .filter(row -> hookType == null || hookType.equals(row.hookType()))
                .filter(row -> enabled == null || enabled == row.enabled())
                .sorted(Comparator.comparingInt(ActionDefinition::sortIndex))
                .toList();
    }

    @Override
    public List<ActionDefinition> findEnabled(String instId, String hookType) {
        return rows.stream()
                .filter(row -> row.instId().equals(instId))
                .filter(row -> hookType.equals(row.hookType()))
                .filter(ActionDefinition::enabled)
                .sorted(Comparator.comparingInt(ActionDefinition::sortIndex))
                .toList();
    }

    @Override
    public ActionDefinition findById(String instId, String id) {
        return rows.stream()
                .filter(row -> row.instId().equals(instId) && row.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    @Override
    public ActionDefinition insert(String instId, ActionDraft draft, String createdBy) {
        inserts++;
        ActionDefinition created = new ActionDefinition("action-" + inserts, instId,
                draft.appId(), draft.name(), draft.hookType(), draft.expression(),
                draft.enabled(), draft.sortIndex(), draft.endpoint(), draft.secret(), createdBy,
                CREATED);
        rows.add(created);
        return created;
    }

    @Override
    public ActionDefinition update(String instId, String id, ActionDraft draft) {
        ActionDefinition existing = findById(instId, id);
        if (existing == null) {
            return null;
        }
        String secret = draft.secret() == null ? existing.secret() : draft.secret();
        ActionDefinition updated = new ActionDefinition(id, instId, draft.appId(), draft.name(),
                draft.hookType(), draft.expression(), draft.enabled(), draft.sortIndex(),
                draft.endpoint(), secret, existing.createdBy(), existing.createdDate());
        rows.set(rows.indexOf(existing), updated);
        return updated;
    }

    @Override
    public boolean delete(String instId, String id) {
        ActionDefinition existing = findById(instId, id);
        return existing != null && rows.remove(existing);
    }
}