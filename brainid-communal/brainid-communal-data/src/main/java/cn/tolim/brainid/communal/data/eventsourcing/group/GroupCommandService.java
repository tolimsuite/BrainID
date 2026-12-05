package cn.tolim.brainid.communal.data.eventsourcing.group;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventDraft;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class GroupCommandService {

    private final DomainEventStore eventStore;
    private final ProjectionDispatcher dispatcher;
    private final GroupsService groupsService;

    public GroupCommandService(DomainEventStore eventStore, ProjectionDispatcher dispatcher,
                               GroupsService groupsService) {
        this.eventStore = eventStore;
        this.dispatcher = dispatcher;
        this.groupsService = groupsService;
    }

    public GroupState create(String instId, GroupState state, Actor actor) {
        dispatcher.applyInTransaction(eventStore.append(instId, GroupEvents.AGGREGATE_TYPE,
                state.id(), 0L, List.of(groupDraft(GroupEvents.GROUP_CREATED, state)), actor));
        return state;
    }

    public void update(String instId, GroupChange change, List<GroupChange> descendants,
                       Actor actor) {
        List<DomainEvent> events = new ArrayList<>(
                appendChange(instId, change, GroupEvents.GROUP_UPDATED, actor));
        for (GroupChange descendant : descendants) {
            events.addAll(appendChange(instId, descendant, GroupEvents.GROUP_UPDATED, actor));
        }
        dispatcher.applyInTransaction(List.copyOf(events));
    }

    public void delete(String instId, String groupId, Actor actor) {
        Groups stored = groupsService.get(groupId, instId);
        if (stored == null) {
            throw new NotFoundException("GROUP_NOT_FOUND", "Group was not found: " + groupId);
        }
        GroupState state = GroupState.from(stored);
        long version = eventStore.currentVersion(GroupEvents.AGGREGATE_TYPE, groupId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            drafts.add(groupDraft(GroupEvents.GROUP_IMPORTED, state));
        }
        drafts.add(groupDraft(GroupEvents.GROUP_DELETED, state));
        dispatcher.applyInTransaction(eventStore.append(instId, GroupEvents.AGGREGATE_TYPE,
                groupId, version, drafts, actor));
    }

    public void addMembers(String instId, String groupId, List<GroupMemberRef> members,
                           Actor actor) {
        appendMemberEvents(instId, groupId, GroupEvents.GROUP_MEMBER_ADDED, members, actor);
    }

    public void removeMembers(String instId, String groupId, List<GroupMemberRef> members,
                              Actor actor) {
        appendMemberEvents(instId, groupId, GroupEvents.GROUP_MEMBER_REMOVED, members, actor);
    }

    // Standalone wiring entry point, so it opens the transaction that DomainEventStore.append relies on.
    @Transactional
    public int bootstrapGroup(String instId, Actor actor) {
        Groups filter = new Groups();
        filter.setInstId(instId);
        List<DomainEvent> events = new ArrayList<>();
        int imported = 0;
        for (Groups stored : groupsService.query(filter)) {
            long version = eventStore.currentVersion(GroupEvents.AGGREGATE_TYPE, stored.getId());
            if (version > 0) {
                continue;
            }
            events.addAll(eventStore.append(instId, GroupEvents.AGGREGATE_TYPE, stored.getId(),
                    0L, List.of(groupDraft(GroupEvents.GROUP_IMPORTED, GroupState.from(stored))),
                    actor));
            imported++;
        }
        if (!events.isEmpty()) {
            dispatcher.applyInTransaction(events);
        }
        return imported;
    }

    private List<DomainEvent> appendChange(String instId, GroupChange change, String eventType,
                                           Actor actor) {
        String groupId = change.updated().id();
        long version = eventStore.currentVersion(GroupEvents.AGGREGATE_TYPE, groupId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            drafts.add(groupDraft(GroupEvents.GROUP_IMPORTED, change.previous()));
        }
        drafts.add(groupDraft(eventType, change.updated()));
        return eventStore.append(instId, GroupEvents.AGGREGATE_TYPE, groupId, version, drafts,
                actor);
    }

    private void appendMemberEvents(String instId, String groupId, String eventType,
                                    List<GroupMemberRef> members, Actor actor) {
        long version = eventStore.currentVersion(GroupEvents.AGGREGATE_TYPE, groupId);
        List<EventDraft> drafts = new ArrayList<>();
        if (version == 0) {
            // Import the stored row at version 1 so the stream starts from the persisted state.
            Groups stored = groupsService.get(groupId, instId);
            if (stored != null) {
                drafts.add(groupDraft(GroupEvents.GROUP_IMPORTED, GroupState.from(stored)));
            }
        }
        for (GroupMemberRef member : members) {
            drafts.add(memberDraft(eventType, groupId, member));
        }
        dispatcher.applyInTransaction(eventStore.append(instId, GroupEvents.AGGREGATE_TYPE,
                groupId, version, drafts, actor));
    }

    private static EventDraft groupDraft(String eventType, GroupState state) {
        return EventDraft.of(eventType, state.toPayload());
    }

    private static EventDraft memberDraft(String eventType, String groupId, GroupMemberRef member) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("groupId", groupId);
        payload.put("memberId", member.memberId());
        payload.put("type", member.type());
        return EventDraft.of(eventType, payload);
    }
}