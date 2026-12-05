package cn.tolim.brainid.communal.data.eventsourcing.policy;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.authorization.PolicyDefinition;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyRepository;
import cn.tolim.brainid.communal.data.authorization.PolicyRule;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventDraft;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class PolicyCommandService {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final DomainEventStore eventStore;
    private final ProjectionDispatcher dispatcher;
    private final PolicyRepository policyRepository;
    private final PolicyEngine policyEngine;

    public PolicyCommandService(DomainEventStore eventStore, ProjectionDispatcher dispatcher,
                                PolicyRepository policyRepository, PolicyEngine policyEngine) {
        this.eventStore = eventStore;
        this.dispatcher = dispatcher;
        this.policyRepository = policyRepository;
        this.policyEngine = policyEngine;
    }

    public PolicyState add(String instId, PolicyDefinition definition, String createdBy,
                           Actor actor) {
        policyEngine.validateDefinition(definition);
        PolicyState state = new PolicyState(ID_GENERATOR.generate(), definition.ptype(),
                definition.v0(), definition.v1(), definition.v2(), definition.v3(),
                definition.v4(), definition.v5(), definition.conditionExpr(), createdBy);
        List<DomainEvent> events = eventStore.append(instId, PolicyEvents.AGGREGATE_TYPE,
                state.id(), 0L,
                List.of(EventDraft.of(PolicyEvents.POLICY_ADDED, state.toPayload())), actor);
        dispatcher.applyInTransaction(events);
        policyEngine.invalidate(instId);
        return state;
    }

    public void delete(String instId, String ruleId, Actor actor) {
        PolicyRule rule = policyRepository.findById(instId, ruleId);
        if (rule == null) {
            throw new NotFoundException("POLICY_RULE_NOT_FOUND",
                    "Policy rule was not found: " + ruleId);
        }
        PolicyState state = PolicyState.from(rule);
        long version = eventStore.currentVersion(PolicyEvents.AGGREGATE_TYPE, ruleId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            drafts.add(EventDraft.of(PolicyEvents.POLICY_IMPORTED, state.toPayload()));
        }
        drafts.add(EventDraft.of(PolicyEvents.POLICY_DELETED, state.toPayload()));
        dispatcher.applyInTransaction(eventStore.append(instId, PolicyEvents.AGGREGATE_TYPE,
                ruleId, version, drafts, actor));
        policyEngine.invalidate(instId);
    }

    // Standalone wiring entry point, so it opens the transaction that DomainEventStore.append relies on.
    @Transactional
    public int bootstrapPolicy(String instId, Actor actor) {
        List<DomainEvent> events = new ArrayList<>();
        int imported = 0;
        for (String ptype : List.of(PolicyRule.TYPE_PERMISSION, PolicyRule.TYPE_GROUPING)) {
            for (PolicyRule rule : policyRepository.findByPtype(instId, ptype)) {
                long version = eventStore.currentVersion(PolicyEvents.AGGREGATE_TYPE, rule.id());
                if (version > 0) {
                    continue;
                }
                events.addAll(eventStore.append(instId, PolicyEvents.AGGREGATE_TYPE, rule.id(),
                        0L, List.of(EventDraft.of(PolicyEvents.POLICY_IMPORTED,
                                PolicyState.from(rule).toPayload())), actor));
                imported++;
            }
        }
        if (!events.isEmpty()) {
            dispatcher.applyInTransaction(events);
        }
        return imported;
    }
}