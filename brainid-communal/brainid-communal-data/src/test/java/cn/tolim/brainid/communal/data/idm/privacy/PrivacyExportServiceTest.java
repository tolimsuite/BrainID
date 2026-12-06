package cn.tolim.brainid.communal.data.idm.privacy;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import cn.tolim.brainid.communal.data.passkey.service.UserPasskeyService;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.social.service.SocialsAssociatesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrivacyExportServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private SocialsAssociatesService socialsAssociatesService;
    private UserPasskeyService userPasskeyService;
    private PrivacyDataStore privacyDataStore;
    private GdprRequestStore gdprRequestStore;
    private PrivacyExportService service;

    @BeforeEach
    void setUp() {
        socialsAssociatesService = mock(SocialsAssociatesService.class);
        userPasskeyService = mock(UserPasskeyService.class);
        privacyDataStore = mock(PrivacyDataStore.class);
        gdprRequestStore = mock(GdprRequestStore.class);
        service = new PrivacyExportService(socialsAssociatesService, userPasskeyService,
                privacyDataStore, gdprRequestStore, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void exportContainsProfileBindingsMetadataAndSummariesWithoutCredentials() {
        UserInfo user = user();
        when(socialsAssociatesService.queryByUser(user)).thenReturn(List.of(socialAssociate()));
        when(userPasskeyService.findByUserId("user-1")).thenReturn(List.of(passkey()));
        when(privacyDataStore.recentSessions("inst-1", "user-1", 50))
                .thenReturn(List.of(new LoginSessionSummary(NOW, NOW, "10.0.0.1", "Chrome",
                        "macOS", "local", 1)));
        when(privacyDataStore.auditSummary("inst-1", "user-1", 20))
                .thenReturn(new AuditSummary(3, NOW,
                        List.of(new AuditSummary.TypeCount("LOGIN", 3))));
        when(gdprRequestStore.pageByUser("inst-1", "user-1", 0, 50))
                .thenReturn(List.of(new GdprRequest("request-1", "inst-1", "user-1", "alice",
                        GdprRequestType.EXPORT, GdprRequestStatus.COMPLETED, NOW, NOW, "{}")));

        UserPrivacyExport export = service.export(user);

        assertThat(export.generatedAt()).isEqualTo(NOW);
        assertThat(export.profile().username()).isEqualTo("alice");
        assertThat(export.profile().email()).isEqualTo("alice@example.test");
        assertThat(export.socialBindings()).containsExactly(
                new UserPrivacyExport.SocialBinding("wechat", "WeChat", NOW));
        assertThat(export.passkeys()).extracting(UserPrivacyExport.PasskeyMetadata::displayName)
                .containsExactly("MacBook");
        assertThat(export.sessions()).extracting(UserPrivacyExport.SessionSummary::sourceIp)
                .containsExactly("10.0.0.1");
        assertThat(export.auditSummary().totalEvents()).isEqualTo(3);
        assertThat(export.privacyRequests()).extracting(
                        UserPrivacyExport.RequestSummary::type)
                .containsExactly("EXPORT");
    }

    @Test
    void exportShapeExcludesCredentialAndSecretFields() {
        assertThat(components(UserPrivacyExport.Profile.class))
                .doesNotContain("password", "decipherable", "sharedSecret",
                        "passwordAnswer", "appLoginPassword", "passwordHistory");
        assertThat(components(UserPrivacyExport.SocialBinding.class))
                .doesNotContain("accessToken", "socialUserId", "exAttribute");
        assertThat(components(UserPrivacyExport.PasskeyMetadata.class))
                .doesNotContain("publicKey", "credentialId", "aaguid");
    }

    @Test
    void exportNeverPrintsStoredSecrets() {
        UserInfo user = user();
        when(socialsAssociatesService.queryByUser(user)).thenReturn(List.of(socialAssociate()));
        when(userPasskeyService.findByUserId("user-1")).thenReturn(List.of(passkey()));
        when(privacyDataStore.recentSessions("inst-1", "user-1", 50)).thenReturn(List.of());
        when(privacyDataStore.auditSummary("inst-1", "user-1", 20))
                .thenReturn(new AuditSummary(0, null, List.of()));
        when(gdprRequestStore.pageByUser("inst-1", "user-1", 0, 50)).thenReturn(List.of());

        String rendered = service.export(user).toString();

        assertThat(rendered)
                .doesNotContain("password-hash")
                .doesNotContain("reversible-secret")
                .doesNotContain("shared-secret")
                .doesNotContain("password-answer")
                .doesNotContain("app-login-secret")
                .doesNotContain("password-history")
                .doesNotContain("access-token-value")
                .doesNotContain("public-key-value")
                .doesNotContain("credential-value");
    }

    @Test
    void passkeysFromAnotherTenantAreIgnored() {
        UserInfo user = user();
        UserPasskey foreign = passkey();
        foreign.setInstId("inst-2");
        when(socialsAssociatesService.queryByUser(user)).thenReturn(List.of());
        when(userPasskeyService.findByUserId("user-1")).thenReturn(List.of(foreign));
        when(privacyDataStore.recentSessions("inst-1", "user-1", 50)).thenReturn(List.of());
        when(privacyDataStore.auditSummary("inst-1", "user-1", 20))
                .thenReturn(new AuditSummary(0, null, List.of()));
        when(gdprRequestStore.pageByUser("inst-1", "user-1", 0, 50)).thenReturn(List.of());

        assertThat(service.export(user).passkeys()).isEmpty();
    }

    private static Set<String> components(Class<?> recordType) {
        return Arrays.stream(recordType.getRecordComponents())
                .map(component -> component.getName())
                .collect(Collectors.toSet());
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.test");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(1);
        user.setCreatedDate(Date.from(NOW));
        user.setLastLoginTime(Date.from(NOW));
        user.setPassword("password-hash");
        user.setDecipherable("reversible-secret");
        user.setSharedSecret("shared-secret");
        user.setPasswordAnswer("password-answer");
        user.setAppLoginPassword("app-login-secret");
        user.setPasswordHistory("password-history");
        return user;
    }

    private static SocialsAssociate socialAssociate() {
        SocialsAssociate associate = new SocialsAssociate();
        associate.setProvider("wechat");
        associate.setProviderName("WeChat");
        associate.setCreatedDate(Date.from(NOW));
        associate.setUserId("user-1");
        associate.setUsername("alice");
        associate.setSocialUserId("openid-1");
        associate.setAccessToken("access-token-value");
        associate.setExAttribute("ex-attribute");
        associate.setInstId("inst-1");
        return associate;
    }

    private static UserPasskey passkey() {
        UserPasskey passkey = new UserPasskey();
        passkey.setId("passkey-1");
        passkey.setUserId("user-1");
        passkey.setCredentialId("credential-value");
        passkey.setPublicKey("public-key-value");
        passkey.setAaguid("aaguid");
        passkey.setDisplayName("MacBook");
        passkey.setDeviceType("singleDevice");
        passkey.setCreatedDate(Date.from(NOW));
        passkey.setLastUsedDate(Date.from(NOW));
        passkey.setStatus(1);
        passkey.setInstId("inst-1");
        return passkey;
    }
}