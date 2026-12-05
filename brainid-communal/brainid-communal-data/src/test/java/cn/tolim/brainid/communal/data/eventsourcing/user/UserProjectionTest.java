package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserProjectionTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate();
    private final UserProjection projection = new UserProjection(userInfoService, jdbcTemplate);

    @Test
    void createdEventInsertsTheRowWhenTheReadModelHasNoCopy() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(false);
        when(userInfoService.insert(any(UserInfo.class), eq(false))).thenReturn(true);

        projection.apply(event(1L, UserEvents.USER_CREATED,
                UserEventPayloads.fullState(storedUser(), true)));

        ArgumentCaptor<UserInfo> inserted = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(inserted.capture(), eq(false));
        UserInfo user = inserted.getValue();
        assertThat(user.getId()).isEqualTo("user-1");
        assertThat(user.getUsername()).isEqualTo("alice");
        assertThat(user.getDisplayName()).isEqualTo("Alice");
        assertThat(user.getEmail()).isEqualTo("alice@example.test");
        assertThat(user.getOrgId()).isEqualTo("org-1");
        assertThat(user.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(user.getPicture()).containsExactly((byte) 1, (byte) 2);
        assertThat(user.getCreatedDate()).isEqualTo(Date.from(Instant.parse("2026-01-01T08:00:00Z")));
        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("update brainid_userinfo set emailverified = ?");
            assertThat(call.args()).containsExactly(1, "1", "user-1", "inst-1");
        });
    }

    @Test
    void createdEventUpdatesTheRowWhenReplayed() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(true);

        projection.apply(event(1L, UserEvents.USER_CREATED,
                UserEventPayloads.fullState(storedUser(), true)));

        verify(userInfoService).update(any(UserInfo.class), eq("inst-1"));
        verify(userInfoService, never()).insert(any(UserInfo.class), eq(false));
    }

    @Test
    void importedEventUpsertsWithoutTouchingVerificationFlags() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(true);

        projection.apply(event(2L, UserEvents.USER_IMPORTED,
                UserEventPayloads.fullState(storedUser(), true)));

        ArgumentCaptor<UserInfo> updated = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).update(updated.capture(), eq("inst-1"));
        assertThat(updated.getValue().getPassword()).isEqualTo("$2a$10$hash");
        assertThat(jdbcTemplate.calls()).isEmpty();
    }

    @Test
    void importedEventFailsWhenTheUpsertCannotWriteTheRow() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(false);
        when(userInfoService.insert(any(UserInfo.class), eq(false))).thenReturn(false);

        assertThatThrownBy(() -> projection.apply(event(2L, UserEvents.USER_IMPORTED,
                UserEventPayloads.fullState(storedUser(), true))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("user-1");
    }

    @Test
    void duplicateUsernameIsReportedAsAConflict() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(false);
        when(userInfoService.insert(any(UserInfo.class), eq(false)))
                .thenThrow(new DuplicateKeyException("uk_brainid_userinfo_username"));

        assertThatThrownBy(() -> projection.apply(event(1L, UserEvents.USER_CREATED,
                UserEventPayloads.fullState(storedUser(), true))))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("USER_USERNAME_CONFLICT"));
    }

    @Test
    void updatedEventWritesMappedColumnsAndVerificationFlags() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(true);
        UserInfo change = storedUser();
        change.setDisplayName("Alice Admin");
        change.setEmailVerified(0);
        change.setMobileVerified(0);

        projection.apply(event(3L, UserEvents.USER_UPDATED,
                UserEventPayloads.fullState(change, false)));

        ArgumentCaptor<UserInfo> updated = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).update(updated.capture(), eq("inst-1"));
        assertThat(updated.getValue().getDisplayName()).isEqualTo("Alice Admin");
        assertThat(updated.getValue().getPassword()).isNull();
        assertThat(updated.getValue().getDecipherable()).isNull();
        assertThat(jdbcTemplate.calls()).singleElement()
                .satisfies(call -> assertThat(call.args())
                        .containsExactly(0, "0", "user-1", "inst-1"));
    }

    @Test
    void updatedEventFailsLoudlyWhenTheRowIsMissing() {
        when(userInfoService.update(any(UserInfo.class), eq("inst-1"))).thenReturn(false);

        assertThatThrownBy(() -> projection.apply(event(3L, UserEvents.USER_UPDATED,
                UserEventPayloads.fullState(storedUser(), false))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("user-1");
        verify(userInfoService, never()).insert(any(UserInfo.class), eq(false));
    }

    @Test
    void statusChangeUpdatesOnlyTheStatusColumn() {
        Map<String, Object> payload = UserEventPayloads.fullState(storedUser(), false);
        payload.put("status", 2);

        projection.apply(event(4L, UserEvents.USER_STATUS_CHANGED, payload));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).isEqualTo(
                    "update brainid_userinfo set status = ? where id = ? and instid = ?");
            assertThat(call.args()).containsExactly(2, "user-1", "inst-1");
        });
        verifyNoInteractions(userInfoService);
    }

    @Test
    void authenticationTypeChangeUpdatesTheAuthnTypeColumn() {
        Map<String, Object> payload = UserEventPayloads.fullState(storedUser(), false);
        payload.put("authnType", 4);

        projection.apply(event(5L, UserEvents.USER_AUTHN_TYPE_CHANGED, payload));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith(
                    "update brainid_userinfo set authntype = ?, modifieddate = current_timestamp");
            assertThat(call.args()).containsExactly(4, "user-1", "inst-1");
        });
        verifyNoInteractions(userInfoService);
    }

    @Test
    void passwordChangeWritesTheEncodedCredentials() {
        Map<String, Object> payload = UserEventPayloads.fullState(storedUser(), true);
        payload.put(UserEventPayloads.PASSWORD, "$2a$10$new");
        payload.put(UserEventPayloads.DECIPHERABLE, null);
        payload.put(UserEventPayloads.PASSWORD_SET_TYPE, 0);
        payload.put(UserEventPayloads.PASSWORD_LAST_SET_TIME, OCCURRED_AT.toEpochMilli());

        projection.apply(event(6L, UserEvents.USER_PASSWORD_CHANGED, payload));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("update brainid_userinfo set password = ?");
            assertThat(call.args()).containsExactly("$2a$10$new", null, 0,
                    new Timestamp(OCCURRED_AT.toEpochMilli()), "user-1", "inst-1");
        });
        verifyNoInteractions(userInfoService);
    }

    @Test
    void deletedEventRemovesTheRow() {
        projection.apply(event(7L, UserEvents.USER_DELETED,
                Map.of("id", "user-1", "instId", "inst-1")));

        verify(userInfoService).delete("user-1", "inst-1");
        assertThat(jdbcTemplate.calls()).isEmpty();
    }

    @Test
    void unknownEventTypeFailsLoudly() {
        assertThatThrownBy(() -> projection.apply(event(8L, "USER_ARCHIVED",
                Map.of("id", "user-1"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("USER_ARCHIVED");
    }

    @Test
    void projectionIsNamespacedToTheUserAggregate() {
        assertThat(projection.name()).isEqualTo("user-read-model");
        assertThat(projection.supports("user")).isTrue();
        assertThat(projection.supports("organization")).isFalse();
    }

    private static UserInfo storedUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.test");
        user.setMobile("13800000000");
        user.setOrgId("org-1");
        user.setDepartment("Engineering");
        user.setOrganization("BrainID");
        user.setStatus(1);
        user.setAuthnType(1);
        user.setEmailVerified(1);
        user.setMobileVerified(1);
        user.setPassword("$2a$10$hash");
        user.setPicture(new byte[]{1, 2});
        user.setCreatedDate(Date.from(Instant.parse("2026-01-01T08:00:00Z")));
        return user;
    }

    private static DomainEvent event(long seq, String eventType, Map<String, Object> payload) {
        return new DomainEvent("event-" + seq, seq, "inst-1", "user", "user-1", seq, eventType,
                EventJson.write(payload), null, "admin-1", "admin", OCCURRED_AT);
    }

    private record Call(String sql, Object[] args) {
    }

    private static final class RecordingJdbcTemplate extends JdbcTemplate {

        private final List<Call> calls = new ArrayList<>();

        List<Call> calls() {
            return List.copyOf(calls);
        }

        @Override
        public int update(String sql, Object... args) {
            calls.add(new Call(sql, args));
            return 1;
        }
    }
}