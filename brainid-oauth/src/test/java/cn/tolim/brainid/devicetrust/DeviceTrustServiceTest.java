package cn.tolim.brainid.devicetrust;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeviceTrustServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private TrustedDeviceRepository deviceRepository;
    private DevicePostureRepository postureRepository;
    private AuditEventPublisher auditEventPublisher;
    private SessionManager sessionManager;
    private DeviceTrustService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        deviceRepository = mock(TrustedDeviceRepository.class);
        postureRepository = mock(DevicePostureRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        sessionManager = mock(SessionManager.class);
        service = new DeviceTrustService(deviceRepository, postureRepository,
                auditEventPublisher, sessionManager, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("user-1");
        currentUser.setUsername("alice");
        currentUser.setInstId("inst-1");
        currentUser.setOrgId("org-1");
    }

    @Test
    void registerCreatesTrustedDeviceWithGeneratedIdAndAudits() {
        DeviceTrustViews.Device device = service.register(currentUser,
                new DeviceTrustViews.RegisterRequest("MacBook", "macOS", null));

        assertThat(device.deviceId()).matches("[A-Za-z0-9_-]{32}");
        assertThat(device.trustState()).isEqualTo("trusted");
        assertThat(device.lastSeen()).isEqualTo(NOW);
        assertThat(device.createdDate()).isEqualTo(NOW);
        assertThat(device.revokedDate()).isNull();
        ArgumentCaptor<TrustedDevice> captor = ArgumentCaptor.forClass(TrustedDevice.class);
        verify(deviceRepository).insert(captor.capture());
        TrustedDevice stored = captor.getValue();
        assertThat(stored.instId()).isEqualTo("inst-1");
        assertThat(stored.userId()).isEqualTo("user-1");
        assertThat(stored.deviceId()).isEqualTo(device.deviceId());
        assertThat(stored.name()).isEqualTo("MacBook");
        assertThat(stored.platform()).isEqualTo("macOS");
        assertThat(stored.trustState()).isEqualTo(TrustState.TRUSTED);
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("DEVICE_TRUST_REGISTERED"), eq("trusted_device"),
                eq(device.id()), eq(Map.of("deviceId", device.deviceId())));
    }

    @Test
    void registerKeepsClientProvidedDeviceId() {
        DeviceTrustViews.Device device = service.register(currentUser,
                new DeviceTrustViews.RegisterRequest(null, null, "client-device-01"));

        assertThat(device.deviceId()).isEqualTo("client-device-01");
        verify(deviceRepository).insert(argThat(
                stored -> "client-device-01".equals(stored.deviceId())));
    }

    @Test
    void registerRejectsMalformedDeviceId() {
        assertThatThrownBy(() -> service.register(currentUser,
                new DeviceTrustViews.RegisterRequest(null, null, "bad device id")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("device id");
        assertThatThrownBy(() -> service.register(currentUser,
                new DeviceTrustViews.RegisterRequest(null, null, "short")))
                .isInstanceOf(ValidationException.class);
        verify(deviceRepository, never()).insert(any());
    }

    @Test
    void registerRefreshesKnownDeviceWithoutCreatingAnotherRow() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "client-device-01"))
                .thenReturn(device("row-1", "client-device-01", TrustState.TRUSTED));

        DeviceTrustViews.Device device = service.register(currentUser,
                new DeviceTrustViews.RegisterRequest("Renamed", null, "client-device-01"));

        assertThat(device.id()).isEqualTo("row-1");
        assertThat(device.name()).isEqualTo("Renamed");
        assertThat(device.platform()).isEqualTo("linux");
        assertThat(device.lastSeen()).isEqualTo(NOW);
        assertThat(device.createdDate()).isEqualTo(Instant.parse("2025-11-01T00:00:00Z"));
        verify(deviceRepository).updateRegistration("inst-1", "user-1", "client-device-01",
                "Renamed", "linux", NOW);
        verify(deviceRepository, never()).insert(any());
    }

    @Test
    void registerRejectsRevokedDevice() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "client-device-01"))
                .thenReturn(device("row-1", "client-device-01", TrustState.REVOKED));

        assertThatThrownBy(() -> service.register(currentUser,
                new DeviceTrustViews.RegisterRequest(null, null, "client-device-01")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("revoked");
        verify(deviceRepository, never()).insert(any());
        verify(deviceRepository, never()).updateRegistration(
                any(), any(), any(), any(), any(), any());
    }

    @Test
    void reportStoresPostureForTheSignedInUser() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "client-device-01"))
                .thenReturn(device("row-1", "client-device-01", TrustState.TRUSTED));

        DeviceTrustViews.Device device = service.report(currentUser,
                new DeviceTrustViews.ReportRequest("client-device-01", true, false,
                        "macOS 15.3", "{\"disk\":\"encrypted\"}"));

        ArgumentCaptor<DevicePosture> captor = ArgumentCaptor.forClass(DevicePosture.class);
        verify(postureRepository).upsert(captor.capture());
        DevicePosture posture = captor.getValue();
        assertThat(posture.instId()).isEqualTo("inst-1");
        assertThat(posture.deviceId()).isEqualTo("client-device-01");
        assertThat(posture.encrypted()).isTrue();
        assertThat(posture.firewall()).isFalse();
        assertThat(posture.osVersion()).isEqualTo("macOS 15.3");
        assertThat(posture.reportedDate()).isEqualTo(NOW);
        assertThat(posture.detail()).isEqualTo("{\"disk\":\"encrypted\"}");
        assertThat(device.lastSeen()).isEqualTo(NOW);
        verify(deviceRepository).touchLastSeen("inst-1", "user-1", "client-device-01", NOW);
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("DEVICE_POSTURE_REPORTED"), eq("trusted_device"),
                eq("row-1"), eq(Map.of("deviceId", "client-device-01",
                        "encrypted", true, "firewall", false)));
    }

    @Test
    void reportRejectsDeviceOfAnotherAccount() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "other-device-01"))
                .thenReturn(null);

        assertThatThrownBy(() -> service.report(currentUser,
                new DeviceTrustViews.ReportRequest("other-device-01", true, true, null, null)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("not registered");
        verify(postureRepository, never()).upsert(any());
    }

    @Test
    void reportRejectsRevokedDevice() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "client-device-01"))
                .thenReturn(device("row-1", "client-device-01", TrustState.REVOKED));

        assertThatThrownBy(() -> service.report(currentUser,
                new DeviceTrustViews.ReportRequest("client-device-01", true, true, null, null)))
                .isInstanceOf(ConflictException.class);
        verify(postureRepository, never()).upsert(any());
    }

    @Test
    void reportRejectsMalformedDeviceId() {
        assertThatThrownBy(() -> service.report(currentUser,
                new DeviceTrustViews.ReportRequest("bad device id", true, true, null, null)))
                .isInstanceOf(ValidationException.class);
        verify(postureRepository, never()).upsert(any());
    }

    @Test
    void listReturnsOnlyTheSignedInUsersDevices() {
        when(deviceRepository.pageByUser("inst-1", "user-1", null, null, 0, 20))
                .thenReturn(List.of(device("row-1", "client-device-01", TrustState.TRUSTED)));
        when(deviceRepository.countByUser("inst-1", "user-1", null, null)).thenReturn(1L);

        DeviceTrustViews.DevicePage page = service.list(currentUser, null, null);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).extracting(DeviceTrustViews.Device::deviceId)
                .containsExactly("client-device-01");
    }

    @Test
    void listCapsThePageSize() {
        when(deviceRepository.pageByUser("inst-1", "user-1", null, null, 0, 100))
                .thenReturn(List.of());
        when(deviceRepository.countByUser("inst-1", "user-1", null, null)).thenReturn(0L);

        assertThat(service.list(currentUser, null, 500).size()).isEqualTo(100);
    }

    @Test
    void listPassesTheTrimmedQueryAndParsedStateToTheRepository() {
        when(deviceRepository.pageByUser("inst-1", "user-1", "mac", TrustState.TRUSTED, 20, 20))
                .thenReturn(List.of(device("row-1", "client-device-01", TrustState.TRUSTED)));
        when(deviceRepository.countByUser("inst-1", "user-1", "mac", TrustState.TRUSTED))
                .thenReturn(21L);

        DeviceTrustViews.DevicePage page = service.list(currentUser, 2, 20, "  mac  ", "trusted");

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(21);
        assertThat(page.rows()).extracting(DeviceTrustViews.Device::deviceId)
                .containsExactly("client-device-01");
    }

    @Test
    void listRejectsAnUnknownState() {
        assertThatThrownBy(() -> service.list(currentUser, null, null, null, "lost"))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "DEVICE_STATE_INVALID");
        verify(deviceRepository, never()).pageByUser(anyString(), anyString(), any(), any(),
                anyInt(), anyInt());
    }

    @Test
    void listRejectsAnOverlongQuery() {
        assertThatThrownBy(() -> service.list(currentUser, null, null, "x".repeat(101), null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "DEVICE_QUERY_TOO_LONG");
        verify(deviceRepository, never()).countByUser(anyString(), anyString(), any(), any());
    }

    @Test
    void revokeAllRevokesTheTrustedDevicesOfTheSignedInUserAndAuditsTheCount() {
        when(deviceRepository.revokeAllTrusted("inst-1", "user-1", NOW)).thenReturn(3);

        DeviceTrustViews.RevokedDevices revoked = service.revokeAll(currentUser);

        assertThat(revoked.revoked()).isEqualTo(3);
        verify(deviceRepository).revokeAllTrusted("inst-1", "user-1", NOW);
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("DEVICE_TRUST_REVOKED_ALL"), eq("trusted_device"),
                eq("user-1"), eq(Map.of("revoked", 3, "sessionsTerminated", 0)));
    }

    @Test
    void revokeAllTerminatesEveryActiveSession() {
        when(deviceRepository.revokeAllTrusted("inst-1", "user-1", NOW)).thenReturn(1);
        when(sessionManager.activeSessions("user-1")).thenReturn(
                List.of(new Session("session-1"), new Session("session-2")));

        service.revokeAll(currentUser);

        verify(sessionManager).terminate("session-1", "user-1", "alice");
        verify(sessionManager).terminate("session-2", "user-1", "alice");
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("DEVICE_TRUST_REVOKED_ALL"), eq("trusted_device"),
                eq("user-1"), eq(Map.of("revoked", 1, "sessionsTerminated", 2)));
    }

    @Test
    void revokeMarksTheDeviceRevokedAndAudits() {
        when(deviceRepository.findById("inst-1", "user-1", "row-1"))
                .thenReturn(device("row-1", "client-device-01", TrustState.TRUSTED));

        DeviceTrustViews.Device device = service.revoke(currentUser, "row-1");

        assertThat(device.trustState()).isEqualTo("revoked");
        assertThat(device.revokedDate()).isEqualTo(NOW);
        verify(deviceRepository).revoke("inst-1", "user-1", "row-1", NOW);
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("DEVICE_TRUST_REVOKED"), eq("trusted_device"),
                eq("row-1"), eq(Map.of("deviceId", "client-device-01")));
    }

    @Test
    void revokeRejectsDeviceOutsideTheSignedInUsersScope() {
        when(deviceRepository.findById("inst-1", "user-1", "row-9")).thenReturn(null);

        assertThatThrownBy(() -> service.revoke(currentUser, "row-9"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("not registered");
        verify(deviceRepository, never()).revoke(any(), any(), any(), any());
    }

    @Test
    void revokeIsIdempotentForAlreadyRevokedDevices() {
        when(deviceRepository.findById("inst-1", "user-1", "row-1"))
                .thenReturn(device("row-1", "client-device-01", TrustState.REVOKED));

        assertThat(service.revoke(currentUser, "row-1").trustState()).isEqualTo("revoked");
        verify(deviceRepository, never()).revoke(any(), any(), any(), any());
    }

    @Test
    void isTrustedRequiresATrustedDeviceOfTheGivenUser() {
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "client-device-01"))
                .thenReturn(device("row-1", "client-device-01", TrustState.TRUSTED));
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "revoked-device-1"))
                .thenReturn(device("row-2", "revoked-device-1", TrustState.REVOKED));
        when(deviceRepository.findByDeviceId("inst-1", "user-1", "unknown-device-1"))
                .thenReturn(null);

        assertThat(service.isTrusted("inst-1", "user-1", "client-device-01")).isTrue();
        assertThat(service.isTrusted("inst-1", "user-1", "revoked-device-1")).isFalse();
        assertThat(service.isTrusted("inst-1", "user-1", "unknown-device-1")).isFalse();
    }

    @Test
    void isTrustedDeviceUsesTheTrustedLookup() {
        when(deviceRepository.existsTrusted("client-device-01")).thenReturn(true);
        when(deviceRepository.existsTrusted("other-device-01")).thenReturn(false);

        assertThat(service.isTrustedDevice("client-device-01")).isTrue();
        assertThat(service.isTrustedDevice("other-device-01")).isFalse();
    }

    private static TrustedDevice device(String id, String deviceId, TrustState state) {
        return new TrustedDevice(id, "inst-1", "user-1", deviceId, "Old", "linux", state,
                Instant.parse("2025-12-01T00:00:00Z"), Instant.parse("2025-11-01T00:00:00Z"),
                state == TrustState.REVOKED ? Instant.parse("2025-12-15T00:00:00Z") : null);
    }
}