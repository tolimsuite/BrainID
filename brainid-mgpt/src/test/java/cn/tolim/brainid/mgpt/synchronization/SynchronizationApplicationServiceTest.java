package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.service.ConnectorsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.syncclient.SyncCheckpointRepository;
import cn.tolim.brainid.communal.data.syncclient.SyncRunReportRepository;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SynchronizationApplicationServiceTest {

    private ConnectorsService connectorsService;
    private SynchroAssociationService synchroAssociationService;
    private SynchronizersService synchronizersService;
    private ApplicationContext applicationContext;
    private SynchronizationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        connectorsService = mock(ConnectorsService.class);
        synchroAssociationService = mock(SynchroAssociationService.class);
        synchronizersService = mock(SynchronizersService.class);
        applicationContext = mock(ApplicationContext.class);
        AdminDtoMapper dtoMapper = new AdminDtoMapper(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build());
        service = new SynchronizationApplicationService(
                connectorsService,
                synchroAssociationService,
                synchronizersService,
                applicationContext,
                mock(PasswordReciprocal.class),
                dtoMapper,
                mock(SyncCheckpointRepository.class),
                mock(SyncRunReportRepository.class),
                Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
    }

    @Test
    void missingSynchronizerServiceFailsBeforeExecution() {
        Synchronizers synchronizer = new Synchronizers();
        synchronizer.setId("sync-1");
        synchronizer.setService("missingService");
        synchronizer.setCredentials("cipher");
        when(synchronizersService.get("sync-1", "inst-1")).thenReturn(synchronizer);
        when(applicationContext.containsBean("missingService")).thenReturn(false);

        assertThatThrownBy(() -> service.execute("sync-1", null, currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missingService");
    }

    @Test
    void concurrentExecutionOfSharedSynchronizerServiceIsRejected() throws Exception {
        Synchronizers synchronizer = new Synchronizers();
        synchronizer.setId("sync-1");
        synchronizer.setService("ldapService");
        when(synchronizersService.get("sync-1", "inst-1")).thenReturn(synchronizer);
        BlockingSynchronizerService blockingService = new BlockingSynchronizerService();
        when(applicationContext.containsBean("ldapService")).thenReturn(true);
        when(applicationContext.getBean("ldapService", ISynchronizerService.class))
                .thenReturn(blockingService);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<?> first = executor.submit(
                    () -> service.execute("sync-1", null, currentUser));
            blockingService.awaitStarted();

            assertThatThrownBy(() -> service.execute("sync-1", null, currentUser))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("already running");

            blockingService.release();
            first.get(5, TimeUnit.SECONDS);
        } finally {
            blockingService.release();
            executor.shutdownNow();
        }
    }

    @Test
    void crossTenantConnectorUpdateIsRejectedBeforeMutation() {
        when(connectorsService.get("connector-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.updateConnector(
                new SynchronizationViews.Connector(
                        "connector-1", "LDAP", 0, null, null, null,
                        null, null, null, null, null, null, null,
                        "1", "inst-2", null),
                currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Connector was not found");

        verify(connectorsService, never()).update(any(), anyString());
    }

    @Test
    void crossTenantMappingUpdateIsRejectedBeforeMutation() {
        when(synchroAssociationService.get("7", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.updateMapping(
                new SynchronizationViews.SyncMapping(
                        7L, 9L, "email", "USER", "mail", null,
                        "email", null, null, null, null, null, null,
                        "inst-2"),
                currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("mapping was not found");

        verify(synchroAssociationService, never()).update(any(), anyString());
    }

    private static final class BlockingSynchronizerService
            implements ISynchronizerService {

        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);

        @Override
        public void sync() throws Exception {
            started.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Synchronizer test release timed out");
            }
        }

        @Override
        public void setSynchronizer(Synchronizers synchronizer) {
        }

        private void awaitStarted() throws InterruptedException {
            if (!started.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Synchronizer did not start");
            }
        }

        private void release() {
            release.countDown();
        }
    }
}
