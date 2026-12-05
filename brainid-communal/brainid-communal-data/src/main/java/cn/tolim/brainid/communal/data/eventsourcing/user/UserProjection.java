package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.Projection;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.Map;

@Component
public class UserProjection implements Projection {

    private final UserInfoService userInfoService;
    private final JdbcTemplate jdbcTemplate;

    public UserProjection(UserInfoService userInfoService, JdbcTemplate jdbcTemplate) {
        this.userInfoService = userInfoService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String name() {
        return UserEvents.PROJECTION_NAME;
    }

    @Override
    public boolean supports(String aggregateType) {
        return UserEvents.AGGREGATE_TYPE.equals(aggregateType);
    }

    @Override
    public void apply(DomainEvent event) {
        Map<String, Object> payload = EventJson.readObject(event.payloadJson());
        switch (event.eventType()) {
            case UserEvents.USER_CREATED -> {
                upsert(event, payload);
                updateVerification(event, payload);
            }
            case UserEvents.USER_IMPORTED -> upsert(event, payload);
            case UserEvents.USER_UPDATED -> {
                updateStoredUser(event, payload);
                updateVerification(event, payload);
            }
            case UserEvents.USER_STATUS_CHANGED -> jdbcTemplate.update(
                    "update brainid_userinfo set status = ? where id = ? and instid = ?",
                    UserEventPayloads.intValue(payload, "status"), event.aggregateId(),
                    event.instId());
            case UserEvents.USER_AUTHN_TYPE_CHANGED -> jdbcTemplate.update(
                    "update brainid_userinfo set authntype = ?, modifieddate = current_timestamp"
                            + " where id = ? and instid = ?",
                    UserEventPayloads.intValue(payload, "authnType"), event.aggregateId(),
                    event.instId());
            case UserEvents.USER_PASSWORD_CHANGED -> updateCredentials(event, payload);
            case UserEvents.USER_DELETED -> userInfoService.delete(event.aggregateId(),
                    event.instId());
            default -> throw new IllegalStateException(
                    "Unsupported user event type " + event.eventType());
        }
    }

    private void upsert(DomainEvent event, Map<String, Object> payload) {
        UserInfo user = UserEventPayloads.toEntity(payload);
        if (userInfoService.update(user, event.instId())) {
            return;
        }
        try {
            if (!userInfoService.insert(user, false)) {
                throw new IllegalStateException(
                        "User read model row could not be written: " + event.aggregateId());
            }
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("USER_USERNAME_CONFLICT",
                    "User " + event.aggregateId() + " collides with an existing username in "
                            + event.instId(), exception);
        }
    }

    private void updateStoredUser(DomainEvent event, Map<String, Object> payload) {
        UserInfo user = UserEventPayloads.toEntity(payload);
        if (!userInfoService.update(user, event.instId())) {
            throw new IllegalStateException(
                    "User read model row is missing for aggregate " + event.aggregateId());
        }
    }

    // The column mapper does not cover the verification flags, so they are written here.
    private void updateVerification(DomainEvent event, Map<String, Object> payload) {
        int emailVerified = UserEventPayloads.intValue(payload,
                UserEventPayloads.EMAIL_VERIFIED);
        int mobileVerified = UserEventPayloads.intValue(payload,
                UserEventPayloads.MOBILE_VERIFIED);
        jdbcTemplate.update("update brainid_userinfo set emailverified = ?, mobileverified = ?"
                        + " where id = ? and instid = ?",
                emailVerified,
                // mobileverified is a varchar column, so its flag travels as text.
                String.valueOf(mobileVerified),
                event.aggregateId(),
                event.instId());
    }

    private void updateCredentials(DomainEvent event, Map<String, Object> payload) {
        jdbcTemplate.update("update brainid_userinfo set password = ?, decipherable = ?,"
                        + " passwordsettype = ?, passwordlastsettime = ?"
                        + " where id = ? and instid = ?",
                UserEventPayloads.stringValue(payload, UserEventPayloads.PASSWORD),
                payload.get(UserEventPayloads.DECIPHERABLE),
                UserEventPayloads.intValue(payload, UserEventPayloads.PASSWORD_SET_TYPE),
                new Timestamp(UserEventPayloads.longValue(payload,
                        UserEventPayloads.PASSWORD_LAST_SET_TIME)),
                event.aggregateId(),
                event.instId());
    }
}