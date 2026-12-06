package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FederatedUserProvisionerTest {

    private UserInfoService userInfoService;

    private FederatedUserProvisioner provisioner;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        provisioner = new FederatedUserProvisioner(userInfoService);
    }

    @Test
    void linksAnExistingAccount() {
        UserInfo existing = new UserInfo();
        existing.setId("user-1");
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1")).thenReturn(existing);

        UserInfo resolved = provisioner.resolve(idp(true, null), Map.of("sub", "alice"));

        assertThat(resolved).isSameAs(existing);
        verify(userInfoService, never()).insert(any());
    }

    @Test
    void rejectsAnUnknownAccountWhenJitIsDisabled() {
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> provisioner.resolve(idp(false, null), Map.of("sub", "alice")))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_USER_NOT_PROVISIONED"));
        verify(userInfoService, never()).insert(any());
    }

    @Test
    void createsAnAccountFromTheDefaultClaimMapping() {
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1")).thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("Random-Pass-1!");
        when(userInfoService.insert(any(UserInfo.class))).thenReturn(true);

        UserInfo created = provisioner.resolve(idp(true, null), Map.of(
                "sub", "subject-1",
                "preferred_username", "alice",
                "email", "alice@example.test",
                "name", "Alice Example",
                "given_name", "Alice",
                "family_name", "Example"));

        ArgumentCaptor<UserInfo> inserted = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(inserted.capture());
        assertThat(inserted.getValue().getId()).isNotBlank();
        assertThat(inserted.getValue().getUsername()).isEqualTo("alice");
        assertThat(inserted.getValue().getEmail()).isEqualTo("alice@example.test");
        assertThat(inserted.getValue().getEmailVerified()).isEqualTo(1);
        assertThat(inserted.getValue().getDisplayName()).isEqualTo("Alice Example");
        assertThat(inserted.getValue().getGivenName()).isEqualTo("Alice");
        assertThat(inserted.getValue().getFamilyName()).isEqualTo("Example");
        assertThat(inserted.getValue().getStatus()).isEqualTo(ConstsStatus.ACTIVE);
        assertThat(inserted.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(inserted.getValue().getPassword()).isEqualTo("Random-Pass-1!");
        assertThat(created.getUsername()).isEqualTo("alice");
    }

    @Test
    void appliesAConfiguredClaimMapping() {
        when(userInfoService.findByUsernameAndInstId("alice@example.test", "inst-1"))
                .thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("Random-Pass-1!");
        when(userInfoService.insert(any(UserInfo.class))).thenReturn(true);

        provisioner.resolve(idp(true,
                        "{\"username\":\"email\",\"displayName\":\"name\",\"email\":\"email\"}"),
                Map.of("sub", "subject-1", "email", "alice@example.test", "name", "Alice"));

        ArgumentCaptor<UserInfo> inserted = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(inserted.capture());
        assertThat(inserted.getValue().getUsername()).isEqualTo("alice@example.test");
        assertThat(inserted.getValue().getDisplayName()).isEqualTo("Alice");
    }

    @Test
    void fallsBackToTheSubjectWhenNoUsernameClaimIsPresent() {
        when(userInfoService.findByUsernameAndInstId("subject-1", "inst-1")).thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("Random-Pass-1!");
        when(userInfoService.insert(any(UserInfo.class))).thenReturn(true);

        provisioner.resolve(idp(true, null), Map.of("sub", "subject-1"));

        verify(userInfoService).findByUsernameAndInstId("subject-1", "inst-1");
    }

    @Test
    void rejectsClaimsWithoutAUsableIdentifier() {
        assertThatThrownBy(() -> provisioner.resolve(idp(true, null), Map.of()))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_IDENTITY_INCOMPLETE"));
        verify(userInfoService, never()).insert(any());
    }

    @Test
    void rejectsAnInvalidAttributeMapping() {
        assertThatThrownBy(() -> provisioner.resolve(
                idp(true, "{\"nickname\":\"nickname\"}"), Map.of("sub", "alice")))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("OIDC_ATTRIBUTE_MAPPING_INVALID"));
        verify(userInfoService, never()).findByUsernameAndInstId(any(), any());
    }

    @Test
    void reportsAUsernameConflictAcrossInstitutions() {
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1")).thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("Random-Pass-1!");
        when(userInfoService.insert(any(UserInfo.class)))
                .thenThrow(new DuplicateKeyException("uk_brainid_userinfo_username"));

        assertThatThrownBy(() -> provisioner.resolve(idp(true, null), Map.of("sub", "alice")))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_USER_CONFLICT"));
        verify(userInfoService).insert(any(UserInfo.class));
    }

    private static FederationOidcIdp idp(boolean jitEnabled, String attributeMapping) {
        return new FederationOidcIdp("idp-1", "inst-1", "https://idp.example.test", "client-1",
                "client-secret", "openid profile email",
                "https://idp.example.test/authorize", "https://idp.example.test/token", null,
                "https://idp.example.test/jwks", attributeMapping, jitEnabled);
    }
}