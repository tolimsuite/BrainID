package cn.tolim.brainid.communal.data.eventsourcing.group;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.Projection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class GroupProjection implements Projection {

    private static final String UPSERT_GROUP = """
            insert into brainid_groups
                (id, instid, groupcode, groupname, category, orgidslist, description, status,
                 parentid, codepath)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            on conflict (id) do update set
                groupcode = excluded.groupcode,
                groupname = excluded.groupname,
                category = excluded.category,
                orgidslist = excluded.orgidslist,
                description = excluded.description,
                status = excluded.status,
                parentid = excluded.parentid,
                codepath = excluded.codepath
            """;

    private static final String DELETE_GROUP =
            "delete from brainid_groups where id = ? and instid = ?";

    private static final String DELETE_GROUP_MEMBERS =
            "delete from brainid_group_member where groupid = ? and instid = ?";

    // The event id is the member row id, so replaying the same added event stays a no-op.
    private static final String INSERT_MEMBER = """
            insert into brainid_group_member (id, groupid, memberid, type, instid)
            values (?, ?, ?, ?, ?)
            on conflict (id) do nothing
            """;

    private static final String DELETE_MEMBER = """
            delete from brainid_group_member
            where groupid = ? and memberid = ? and type = ? and instid = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public GroupProjection(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String name() {
        return GroupEvents.PROJECTION_NAME;
    }

    @Override
    public boolean supports(String aggregateType) {
        return GroupEvents.AGGREGATE_TYPE.equals(aggregateType);
    }

    @Override
    public void apply(DomainEvent event) {
        switch (event.eventType()) {
            case GroupEvents.GROUP_CREATED, GroupEvents.GROUP_UPDATED, GroupEvents.GROUP_IMPORTED ->
                    upsertGroup(event);
            case GroupEvents.GROUP_DELETED -> deleteGroup(event);
            case GroupEvents.GROUP_MEMBER_ADDED -> insertMember(event);
            case GroupEvents.GROUP_MEMBER_REMOVED -> deleteMember(event);
            default -> throw new IllegalStateException(
                    "Unsupported group event type " + event.eventType());
        }
    }

    private void upsertGroup(DomainEvent event) {
        GroupState state = GroupState.fromPayload(EventJson.readObject(event.payloadJson()));
        jdbcTemplate.update(UPSERT_GROUP, state.id(), event.instId(), state.groupCode(),
                state.groupName(), state.category(), state.orgIdsList(), state.description(),
                state.status(), state.parentId(), state.codePath());
    }

    private void deleteGroup(DomainEvent event) {
        GroupState state = GroupState.fromPayload(EventJson.readObject(event.payloadJson()));
        jdbcTemplate.update(DELETE_GROUP, state.id(), event.instId());
        jdbcTemplate.update(DELETE_GROUP_MEMBERS, state.id(), event.instId());
    }

    private void insertMember(DomainEvent event) {
        Map<String, Object> payload = EventJson.readObject(event.payloadJson());
        try {
            jdbcTemplate.update(INSERT_MEMBER, event.id(), payload.get("groupId"),
                    payload.get("memberId"), payload.get("type"), event.instId());
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("GROUP_MEMBER_CONFLICT",
                    "Member " + payload.get("memberId") + " already belongs to group "
                            + payload.get("groupId"), exception);
        }
    }

    private void deleteMember(DomainEvent event) {
        Map<String, Object> payload = EventJson.readObject(event.payloadJson());
        jdbcTemplate.update(DELETE_MEMBER, payload.get("groupId"), payload.get("memberId"),
                payload.get("type"), event.instId());
    }
}