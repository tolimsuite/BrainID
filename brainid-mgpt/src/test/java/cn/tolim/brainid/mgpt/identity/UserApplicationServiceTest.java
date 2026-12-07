package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserApplicationServiceTest {

    private UserInfoService userInfoService;
    private FileUploadService fileUploadService;
    private ConsoleScopeGuard scopeGuard;
    private UserCommandService userCommandService;
    private ActorResolver actorResolver;
    private PasswordPolicyValidatorService passwordPolicyValidatorService;
    private OrganizationsService organizationsService;
    private AdminDtoMapper dtoMapper;
    private UserApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        fileUploadService = mock(FileUploadService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        userCommandService = mock(UserCommandService.class);
        actorResolver = mock(ActorResolver.class);
        passwordPolicyValidatorService = mock(PasswordPolicyValidatorService.class);
        organizationsService = mock(OrganizationsService.class);
        dtoMapper = new AdminDtoMapper(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build());
        service = new UserApplicationService(
                userInfoService,
                fileUploadService,
                mock(HistorySystemLogsService.class),
                dtoMapper,
                scopeGuard,
                organizationsService,
                userCommandService,
                actorResolver,
                passwordPolicyValidatorService,
                mock(UserTagStore.class));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
    }

    @Test
    void crossTenantUserReadIsRejected() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("user-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void orgAdminCannotReadUserOutsideScopes() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        UserInfo target = new UserInfo();
        target.setId("user-1");
        target.setInstId("inst-1");
        target.setOrgId("org-2");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);
        doThrow(new NotFoundException("USER_NOT_FOUND", "User was not found: user-1"))
                .when(scopeGuard).requireUserScope(currentUser, target);

        assertThatThrownBy(() -> service.get("user-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void orgAdminListingIsRestrictedToScopedOrganizations() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1"));
        UserInfo scoped = new UserInfo();
        scoped.setId("user-3");
        scoped.setUsername("carol");
        scoped.setOrgId("org-1");
        when(userInfoService.query(any(Query.class))).thenReturn(List.of(scoped));

        List<UserView> rows = service.fetch(new UserQuery(null, null, null, null, null,
                null, null, null, null, null, 1, 20, null, null, null, null, null), currentUser)
                .rows();

        assertThat(rows).extracting(UserView::username).containsExactly("carol");
        verify(userInfoService).query(any(Query.class));
    }


    @Test
    void getAttachesTheAssignedOrganizationSummary() {
        UserInfo target = new UserInfo();
        target.setId("user-1");
        target.setUsername("alice");
        target.setInstId("inst-1");
        target.setOrgId("org-2");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);
        Organizations organization = new Organizations();
        organization.setId("org-2");
        organization.setOrgCode("RND");
        organization.setOrgName("Research");
        organization.setFullName("Research and Development");
        organization.setInstId("inst-1");
        when(organizationsService.findByIds(List.of("org-2"))).thenReturn(List.of(organization));

        UserView view = service.get("user-1", currentUser);

        assertThat(view.depts()).singleElement()
                .satisfies(dept -> {
                    assertThat(dept.id()).isEqualTo("org-2");
                    assertThat(dept.orgName()).isEqualTo("Research");
                });
    }

    @Test
    void updateClearsTheOrganizationWhenTheRequestExplicitlySendsABlankValue() {
        UserInfo existing = new UserInfo();
        existing.setId("user-1");
        existing.setUsername("alice");
        existing.setDisplayName("Alice");
        existing.setInstId("inst-1");
        existing.setOrgId("org-2");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);
        UserView request = dtoMapper.view(Map.of(
                "id", "user-1",
                "username", "alice",
                "displayName", "Alice",
                "orgId", ""), UserView.class);

        service.update(request, currentUser);

        ArgumentCaptor<UserInfo> change = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).update(eq("inst-1"), eq(existing), change.capture(), eq(Actor.SYSTEM));
        assertThat(change.getValue().getOrgId()).isNull();
    }


    @Test
    void deleteDelegatesTheCurrentTenantAndValidatedIds() {
        UserInfo target = new UserInfo();
        target.setId("user-1");
        target.setInstId("inst-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);

        service.delete(List.of("user-1"), currentUser);

        verify(userCommandService).delete("inst-1", List.of("user-1"), Actor.SYSTEM);
    }

    @Test
    void changePasswordRejectsCrossTenantTarget() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.changePassword(
                new UserChangePasswordRequest("user-1", null, "alice", null,
                        null, null, null, null, "old", "new", "new", null),
                currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
        verify(userCommandService, never()).changePassword(any(), any(), any(), any());
    }

    @Test
    void changePasswordRejectsWeakPasswordBeforeDelegating() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(passwordPolicyValidatorService.validator(any(ChangePassword.class))).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(
                new UserChangePasswordRequest("user-1", null, "alice", null,
                        null, null, null, null, "old", "weak", "weak", null),
                currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PASSWORD_CHANGE_FAILED"));
        verify(userCommandService, never()).changePassword(any(), any(), any(), any());
    }

    @Test
    void changePasswordDelegatesTheEncodedCredential() {
        UserInfo target = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);
        when(passwordPolicyValidatorService.validator(any(ChangePassword.class))).thenReturn(true);

        service.changePassword(new UserChangePasswordRequest("user-1", "user-1", "alice", null,
                null, null, null, null, "old", "Strong#1", "Strong#1", null), currentUser);

        ArgumentCaptor<ChangePassword> captor = ArgumentCaptor.forClass(ChangePassword.class);
        verify(userCommandService).changePassword(
                org.mockito.ArgumentMatchers.eq("inst-1"),
                org.mockito.ArgumentMatchers.eq(target), captor.capture(),
                org.mockito.ArgumentMatchers.eq(Actor.SYSTEM));
        verify(userInfoService).passwordEncoder(any(ChangePassword.class));
        assertThat(captor.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(captor.getValue().getPasswordSetType()).isZero();
    }

    @Test
    void fetchedUserDoesNotSerializeDecipherable() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDecipherable("reversible-secret");
        when(userInfoService.fetchPageResults(any()))
                .thenReturn(new JpaPageResults<>(1, 10, 1L, List.of(user)));

        UserView view = service.fetch(new UserQuery(null, null, null, null, null,
                null, null, null, null, null, 1, 10, null, null, null, null, null), currentUser)
                .rows().get(0);
        String json = JsonMapper.builder().build().writeValueAsString(view);

        assertThat(json).doesNotContain("decipherable")
                .doesNotContain("reversible-secret");
    }

    @Test
    void createRejectsPictureUploadFromAnotherTenant() {
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.create(userView("user-1", "upload-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Picture upload was not found");

        verify(userCommandService, never()).create(any(), any(), any());
    }

    @Test
    void createRejectsPictureUploadOwnedByAnotherUser() {
        FileUpload upload = new FileUpload();
        upload.setCreatedBy("bob");
        upload.setUploaded(new byte[]{1});
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(upload);

        assertThatThrownBy(() -> service.create(userView("user-1", "upload-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Picture upload was not found");

        verify(fileUploadService, never()).delete(anyString(), anyString());
    }

    @Test
    void createConsumesPictureUploadAndDelegatesTheTargetState() {
        FileUpload upload = new FileUpload();
        upload.setCreatedBy("admin");
        upload.setUploaded(new byte[]{1});
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(upload);

        service.create(userView("user-1", "upload-1"), currentUser);

        verify(fileUploadService).delete("upload-1", "inst-1");
        ArgumentCaptor<UserInfo> encoded = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).passwordEncoder(encoded.capture());
        ArgumentCaptor<UserInfo> delegated = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).create(
                org.mockito.ArgumentMatchers.eq("inst-1"), delegated.capture(),
                org.mockito.ArgumentMatchers.eq(Actor.SYSTEM));
        assertThat(delegated.getValue()).isSameAs(encoded.getValue());
        assertThat(delegated.getValue().getPicture()).containsExactly((byte) 1);
        assertThat(delegated.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(delegated.getValue().getId()).isNotBlank();
    }

    @Test
    void updateResetsVerificationOnlyForChangedContactFields() {
        UserInfo existing = user("user-1");
        existing.setEmail("old@example.test");
        existing.setMobile("13800000000");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);

        service.update(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build()
                .readValue("{\"id\":\"user-1\",\"email\":\"new@example.test\","
                        + "\"mobile\":\"13800000000\","
                        + "\"emailVerified\":1,\"mobileVerified\":1}", UserView.class), currentUser);

        ArgumentCaptor<UserInfo> change = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).update(
                org.mockito.ArgumentMatchers.eq("inst-1"),
                org.mockito.ArgumentMatchers.eq(existing), change.capture(),
                org.mockito.ArgumentMatchers.eq(Actor.SYSTEM));
        assertThat(change.getValue().getEmailVerified()).isZero();
        assertThat(change.getValue().getMobileVerified()).isEqualTo(1);
    }

    @Test
    void updateDropsRequestCredentialsBeforeDelegating() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));

        service.update(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build()
                .readValue("{\"id\":\"user-1\",\"displayName\":\"Alice\","
                        + "\"password\":\"plain-secret\",\"decipherable\":\"reversible\"}",
                        UserView.class), currentUser);

        ArgumentCaptor<UserInfo> change = ArgumentCaptor.forClass(UserInfo.class);
        verify(userCommandService).update(anyString(), any(UserInfo.class), change.capture(),
                any(Actor.class));
        assertThat(change.getValue().getPassword()).isNull();
        assertThat(change.getValue().getDecipherable()).isNull();
        assertThat(change.getValue().getDisplayName()).isEqualTo("Alice");
    }

    @Test
    void updateStatusDelegatesTheLoadedRowAndNewStatus() {
        UserInfo loaded = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(loaded);

        service.updateStatus(new UserQuery("user-1", null, null, null, null, null,
                null, null, null, 2, null, null, null, null, null, null, null), currentUser);

        verify(userCommandService).updateStatus("inst-1", loaded, 2, Actor.SYSTEM);
    }

    @Test
    void updateAuthenticationTypeDelegatesTheRequestedType() {
        UserInfo existing = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);

        service.updateAuthenticationType(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build()
                .readValue("{\"id\":\"user-1\",\"authnType\":4}", UserView.class), currentUser);

        verify(userCommandService).updateAuthnType("inst-1", existing, 4, Actor.SYSTEM);
    }

    private UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setInstId("inst-1");
        return user;
    }

    private UserView userView(String id, String pictureId) {
        return JsonMapper.builder().build().readValue(
                "{\"id\":\"" + id + "\",\"pictureId\":\"" + pictureId + "\"}",
                UserView.class);
    }
}