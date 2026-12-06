package cn.tolim.brainid.mgpt.siem;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.siem.SiemCheckpointRepository;
import cn.tolim.brainid.communal.data.siem.SiemFormat;
import cn.tolim.brainid.communal.data.siem.SiemProtocol;
import cn.tolim.brainid.communal.data.siem.SiemSender;
import cn.tolim.brainid.communal.data.siem.SiemTarget;
import cn.tolim.brainid.communal.data.siem.SiemTargetRepository;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SiemApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T00:00:00Z");

    private SiemTargetRepository targetRepository;

    private SiemCheckpointRepository checkpointRepository;

    private SiemSender sender;

    private AuditEventPublisher publisher;

    private SiemApplicationService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        targetRepository = mock(SiemTargetRepository.class);
        checkpointRepository = mock(SiemCheckpointRepository.class);
        sender = mock(SiemSender.class);
        publisher = mock(AuditEventPublisher.class);
        service = new SiemApplicationService(targetRepository, checkpointRepository, sender,
                publisher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createStoresAnActiveTargetForTheCurrentInstitution() {
        SiemViews.Target created = service.create(request("TCP", "rfc5424", false, null),
                currentUser);

        ArgumentCaptor<SiemTarget> stored = ArgumentCaptor.forClass(SiemTarget.class);
        verify(targetRepository).insert(stored.capture());
        SiemTarget target = stored.getValue();
        assertThat(target.instId()).isEqualTo("inst-1");
        assertThat(target.protocol()).isEqualTo(SiemProtocol.TCP);
        assertThat(target.format()).isEqualTo(SiemFormat.RFC5424);
        assertThat(target.facility()).isEqualTo(SiemTarget.DEFAULT_FACILITY);
        assertThat(target.status()).isEqualTo(SiemTarget.ACTIVE);
        assertThat(target.createdBy()).isEqualTo("admin");
        assertThat(created.protocol()).isEqualTo("TCP");
        verify(publisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("SIEM_TARGET_CREATED"), eq("siem_target"), any(), any());
    }

    @Test
    void rejectsTlsOverUdp() {
        assertThatThrownBy(() -> service.create(request("UDP", "CEF", true, null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SIEM_TLS_REQUIRES_TCP"));
        verify(targetRepository, never()).insert(any());
    }

    @Test
    void rejectsAnUnknownProtocol() {
        assertThatThrownBy(() -> service.create(request("SCTP", "CEF", false, null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SIEM_PROTOCOL_INVALID"));
    }

    @Test
    void readsTargetsInTheCallerInstitutionOnly() {
        when(targetRepository.find("inst-1", "target-2")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("target-2", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SIEM_TARGET_NOT_FOUND"));
    }

    @Test
    void deleteRemovesTheTargetAndItsCheckpoint() {
        SiemTarget target = target();
        when(targetRepository.find("inst-1", "target-1")).thenReturn(Optional.of(target));
        when(targetRepository.delete("inst-1", "target-1")).thenReturn(true);

        service.delete("target-1", currentUser);

        verify(checkpointRepository).deleteByTarget("inst-1", "target-1");
        verify(publisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("SIEM_TARGET_DELETED"), eq("siem_target"), eq("target-1"), any());
    }

    @Test
    void testSendsAProbeMessageToTheStoredTarget() {
        SiemTarget target = target();
        when(targetRepository.find("inst-1", "target-1")).thenReturn(Optional.of(target));
        when(sender.send(any(), any())).thenReturn(SiemSender.Result.success());

        SiemViews.TestResult result =
                service.test(new SiemViews.TestRequest("target-1"), currentUser);

        assertThat(result.delivered()).isTrue();
        assertThat(result.error()).isNull();
        verify(sender).send(eq(target), contains("SIEM_TEST"));
    }

    @Test
    void listsTargetsPage() {
        when(targetRepository.page("inst-1", 20, 0)).thenReturn(List.of(target()));
        when(targetRepository.count("inst-1")).thenReturn(1L);

        PageResult<SiemViews.Target> page = service.list(null, null, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalPage()).isEqualTo(1);
        assertThat(page.records()).isEqualTo(1);
        assertThat(page.rows()).singleElement()
                .satisfies(row -> assertThat(row.name()).isEqualTo("primary-siem"));
    }

    private static SiemViews.TargetRequest request(String protocol, String format, Boolean tls,
                                                   Integer facility) {
        return new SiemViews.TargetRequest("primary-siem", "siem.example.com", 514, protocol,
                format, facility, tls, null);
    }

    private static SiemTarget target() {
        return new SiemTarget("target-1", "inst-1", "primary-siem", "siem.example.com", 514,
                SiemProtocol.TCP, SiemFormat.CEF, SiemTarget.DEFAULT_FACILITY, true,
                SiemTarget.ACTIVE, "admin", NOW);
    }
}