package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OpenApiUserServiceTest {

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final OrganizationsService organizationsService = mock(OrganizationsService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PasswordPolicyValidatorService passwordPolicyValidatorService =
            mock(PasswordPolicyValidatorService.class);
    private final UserCommandService userCommandService = mock(UserCommandService.class);
    private final ActorResolver actorResolver = mock(ActorResolver.class);
    private final OpenApiUserService service = new OpenApiUserService(
            userInfoService, organizationsService, jdbcTemplate,
            passwordPolicyValidatorService, userCommandService, actorResolver);

    @Test
    void rejectsUsersFromAnotherTenant() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "user-1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("user-1");
    }

    @Test
    void returnsUsersFromTheAuthenticatedTenant() {
        UserInfo user = user("user-1", "inst-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);

        UserView view = service.get("inst-1", "user-1");

        assertThat(view.id()).isEqualTo("user-1");
        assertThat(view.username()).isEqualTo("alice");
        assertThat(view.active()).isTrue();
    }

    @Test
    void rejectsDuplicateUsernamesAcrossTenants() {
        when(userInfoService.findByUsername("alice")).thenReturn(user("user-2", "inst-2"));

        assertThatThrownBy(() -> service.create("inst-1", new UserCreateRequest(
                "alice", "secret-password", null, null, null, null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("alice");
        verifyNoInteractions(userCommandService);
    }

    @Test
    void rejectsSuppliedPasswordsThatViolateThePasswordPolicy() {
        when(userInfoService.findByUsername("alice")).thenReturn(null);
        when(passwordPolicyValidatorService.validator(any(ChangePassword.class)))
                .thenReturn(false);

        assertThatThrownBy(() -> service.create("inst-1", new UserCreateRequest(
                "alice", "weak-password", null, null, null, null, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("USER_PASSWORD_POLICY"));
        verifyNoInteractions(userCommandService);
    }

    @Test
    void createsUsersThroughTheCommandServiceWithTheSuppliedPassword() {
        when(userInfoService.findByUsername("alice")).thenReturn(null);
        when(passwordPolicyValidatorService.validator(any(ChangePassword.class)))
                .thenReturn(true);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
        when(userInfoService.get(anyString(), eq("inst-1")))
                .thenAnswer(invocation -> user(invocation.getArgument(0), "inst-1"));

        service.create("inst-1", new UserCreateRequest(" alice ", "secret-password",
                "Alice", "alice@example.com", null, null, true));

        ArgumentCaptor<UserInfo> captured = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).create(eq("inst-1"), captured.capture(), eq(Actor.SYSTEM));
        UserInfo created = captured.getValue();
        assertThat(created.getId()).isNotBlank();
        assertThat(created.getUsername()).isEqualTo("alice");
        assertThat(created.getPassword()).isEqualTo("secret-password");
        assertThat(created.getInstId()).isEqualTo("inst-1");
        assertThat(created.getStatus()).isEqualTo(1);
        assertThat(created.getCreatedDate()).isNotNull();
        verify(userInfoService).passwordEncoder(created);
    }

    @Test
    void keepsGeneratingPasswordsWithoutApplyingThePolicyToThem() {
        when(userInfoService.findByUsername("alice")).thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("generated-password");
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
        when(userInfoService.get(anyString(), eq("inst-1")))
                .thenAnswer(invocation -> user(invocation.getArgument(0), "inst-1"));

        service.create("inst-1", new UserCreateRequest("alice", null, null, null,
                null, null, null));

        ArgumentCaptor<UserInfo> captured = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).create(eq("inst-1"), captured.capture(), eq(Actor.SYSTEM));
        assertThat(captured.getValue().getPassword()).isEqualTo("generated-password");
        verify(passwordPolicyValidatorService, never()).validator(any(ChangePassword.class));
    }

    @Test
    void updatesOnlyTheProvidedFieldsThroughTheCommandService() {
        UserInfo existing = user("user-1", "inst-1");
        existing.setDisplayName("Alice");
        existing.setEmail("alice@example.com");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);

        service.update("inst-1", "user-1", new UserUpdateRequest(
                "Alice Smith", null, null, null, false));

        ArgumentCaptor<UserInfo> captured = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).update(eq("inst-1"), eq(existing), captured.capture(),
                eq(Actor.SYSTEM));
        UserInfo change = captured.getValue();
        assertThat(change.getDisplayName()).isEqualTo("Alice Smith");
        assertThat(change.getEmail()).isNull();
        assertThat(change.getStatus()).isEqualTo(2);
    }

    @Test
    void deletesUsersThroughTheCommandService() {
        UserInfo existing = user("user-1", "inst-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);

        service.delete("inst-1", "user-1");

        verify(userCommandService).delete("inst-1", java.util.List.of("user-1"), Actor.SYSTEM);
    }

    private static UserInfo user(String id, String instId) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername("alice");
        user.setInstId(instId);
        user.setStatus(1);
        return user;
    }
}