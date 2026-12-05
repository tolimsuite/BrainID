package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventDraft;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class UserCommandService {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final DomainEventStore eventStore;
    private final ProjectionDispatcher dispatcher;
    private final UserInfoService userInfoService;

    public UserCommandService(DomainEventStore eventStore, ProjectionDispatcher dispatcher,
                              UserInfoService userInfoService) {
        this.eventStore = eventStore;
        this.dispatcher = dispatcher;
        this.userInfoService = userInfoService;
    }

    public void create(String instId, UserInfo user, Actor actor) {
        List<DomainEvent> events = eventStore.append(instId, UserEvents.AGGREGATE_TYPE,
                user.getId(), 0L,
                List.of(draft(UserEvents.USER_CREATED, UserEventPayloads.fullState(user, true))),
                actor);
        dispatcher.applyInTransaction(events);
    }

    public void update(String instId, UserInfo existing, UserInfo change, Actor actor) {
        UserInfo target = UserEventPayloads.merge(existing, change);
        append(instId, existing, target.getId(),
                draft(UserEvents.USER_UPDATED, UserEventPayloads.fullState(target, false)), actor);
    }

    public void updateStatus(String instId, UserInfo existing, int status, Actor actor) {
        UserInfo target = UserEventPayloads.copy(existing);
        target.setStatus(status);
        append(instId, existing, target.getId(),
                draft(UserEvents.USER_STATUS_CHANGED, UserEventPayloads.fullState(target, false)),
                actor);
    }

    public void changePassword(String instId, UserInfo existing, ChangePassword change,
                               Actor actor) {
        UserInfo target = UserEventPayloads.copy(existing);
        target.setPassword(change.getPassword());
        target.setDecipherable(change.getDecipherable());
        Map<String, Object> payload = UserEventPayloads.fullState(target, true);
        payload.put(UserEventPayloads.PASSWORD_SET_TYPE, change.getPasswordSetType());
        payload.put(UserEventPayloads.PASSWORD_LAST_SET_TIME, change.getPasswordLastSetTime());
        append(instId, existing, existing.getId(),
                draft(UserEvents.USER_PASSWORD_CHANGED, payload), actor);
    }

    public void updateAuthnType(String instId, UserInfo existing, int authnType, Actor actor) {
        UserInfo target = UserEventPayloads.copy(existing);
        target.setAuthnType(authnType);
        append(instId, existing, target.getId(),
                draft(UserEvents.USER_AUTHN_TYPE_CHANGED,
                        UserEventPayloads.fullState(target, false)), actor);
    }

    public void delete(String instId, List<String> userIds, Actor actor) {
        List<DomainEvent> events = new ArrayList<>();
        for (String userId : userIds) {
            long version = eventStore.currentVersion(UserEvents.AGGREGATE_TYPE, userId);
            List<EventDraft> drafts = new ArrayList<>();
            if (version == 0) {
                UserInfo stored = userInfoService.get(userId, instId);
                if (stored != null) {
                    drafts.add(importDraft(stored));
                }
            }
            drafts.add(draft(UserEvents.USER_DELETED, Map.of("id", userId, "instId", instId)));
            events.addAll(eventStore.append(instId, UserEvents.AGGREGATE_TYPE, userId, version,
                    drafts, actor));
        }
        dispatcher.applyInTransaction(events);
    }

    public void importUsers(String instId, List<UserInfo> users, Actor actor) {
        List<DomainEvent> events = new ArrayList<>();
        for (UserInfo user : users) {
            if (user.getId() == null || user.getId().isBlank()) {
                user.setId(ID_GENERATOR.generate());
            }
            events.addAll(eventStore.append(instId, UserEvents.AGGREGATE_TYPE, user.getId(), 0L,
                    List.of(draft(UserEvents.USER_IMPORTED,
                            UserEventPayloads.fullState(user, true))), actor));
        }
        dispatcher.applyInTransaction(events);
    }

    // Standalone wiring entry point, so it opens the transaction that DomainEventStore.append relies on.
    @Transactional
    public int bootstrapUser(String instId) {
        List<DomainEvent> events = new ArrayList<>();
        int imported = 0;
        for (UserInfo stored : userInfoService.query(Query.builder().eq("instid", instId))) {
            if (eventStore.currentVersion(UserEvents.AGGREGATE_TYPE, stored.getId()) != 0) {
                continue;
            }
            events.addAll(eventStore.append(instId, UserEvents.AGGREGATE_TYPE, stored.getId(), 0L,
                    List.of(importDraft(stored)), Actor.SYSTEM));
            imported++;
        }
        if (!events.isEmpty()) {
            dispatcher.applyInTransaction(events);
        }
        return imported;
    }

    private void append(String instId, UserInfo existing, String userId, EventDraft change,
                        Actor actor) {
        long version = eventStore.currentVersion(UserEvents.AGGREGATE_TYPE, userId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            drafts.add(importDraft(existing));
        }
        drafts.add(change);
        dispatcher.applyInTransaction(eventStore.append(instId, UserEvents.AGGREGATE_TYPE, userId,
                version, drafts, actor));
    }

    private static EventDraft importDraft(UserInfo stored) {
        return draft(UserEvents.USER_IMPORTED, UserEventPayloads.fullState(stored, true));
    }

    private static EventDraft draft(String eventType, Map<String, Object> payload) {
        return EventDraft.of(eventType, payload);
    }
}