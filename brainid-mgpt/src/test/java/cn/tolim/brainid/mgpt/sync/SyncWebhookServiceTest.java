package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.mgpt.synchronization.SynchronizationApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class SyncWebhookServiceTest {

    private static final String SHARED_TOKEN = "shared-webhook-secret";

    private static final String SYNCHRONIZER_ID = "sync-1";

    private final List<Runnable> submitted = new ArrayList<>();

    private final Executor recordingExecutor = submitted::add;

    private InMemoryTargetStore targetStore;

    private SynchronizationApplicationService synchronizationService;

    private SyncWebhookService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        targetStore = new InMemoryTargetStore();
        synchronizationService = mock(SynchronizationApplicationService.class);
        service = new SyncWebhookService(targetStore, synchronizationService, SHARED_TOKEN,
                recordingExecutor);
        currentUser = new UserInfo();
        currentUser.setInstId("1");
        targetStore.save(target("dingtalkSynchronizerService", "1", null));
    }

    @Test
    void queuesOneIncrementalRunWhenTheSharedTokenMatches() {
        SyncWebhookViews.SyncEventAccepted accepted =
                service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));

        assertThat(accepted.accepted()).isTrue();
        assertThat(submitted).hasSize(1);
        submitted.getFirst().run();
        verify(synchronizationService).execute(eq(SYNCHRONIZER_ID),
                eq(SyncMode.INCREMENTAL.name()), any(UserInfo.class));
    }

    @Test
    void derivesTheInstitutionFromTheMatchedSynchronizerRow() {
        targetStore.save(new SyncWebhookTarget(SYNCHRONIZER_ID, "7",
                "dingtalkSynchronizerService", "1", null));

        service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));
        submitted.getFirst().run();

        verify(synchronizationService).execute(eq(SYNCHRONIZER_ID),
                eq(SyncMode.INCREMENTAL.name()),
                org.mockito.ArgumentMatchers.argThat(scope -> "7".equals(scope.getInstId())));
    }

    @Test
    void usesTheIssuedTokenInsteadOfTheSharedToken() {
        SyncWebhookViews.WebhookTokenIssued issued = service.rotate(SYNCHRONIZER_ID, currentUser);

        assertThat(issued.token()).isNotBlank();
        assertThat(issued.token()).isNotEqualTo(SHARED_TOKEN);
        assertThat(service.accept(SYNCHRONIZER_ID, issued.token(), event("dingtalk"))
                .accepted()).isTrue();
        assertThatThrownBy(() -> service.accept(SYNCHRONIZER_ID, SHARED_TOKEN,
                event("dingtalk")))
                .isInstanceOfSatisfying(UnauthorizedException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SYNC_WEBHOOK_TOKEN_INVALID"));
    }

    @Test
    void rejectsAPresentedTokenThatDoesNotMatch() {
        assertThatThrownBy(() -> service.accept(SYNCHRONIZER_ID, "other-secret",
                event("dingtalk")))
                .isInstanceOfSatisfying(UnauthorizedException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SYNC_WEBHOOK_TOKEN_INVALID"));
        assertThat(submitted).isEmpty();
        verifyNoInteractions(synchronizationService);
    }

    @Test
    void rejectsAMissingToken() {
        SyncWebhookService withoutToken = new SyncWebhookService(targetStore,
                synchronizationService, "", recordingExecutor);

        assertThatThrownBy(() -> withoutToken.accept(SYNCHRONIZER_ID, null, event("dingtalk")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void rejectsEveryTokenWhenNoTokenIsConfigured() {
        SyncWebhookService withoutToken = new SyncWebhookService(targetStore,
                synchronizationService, "", recordingExecutor);

        assertThatThrownBy(() -> withoutToken.accept(SYNCHRONIZER_ID, "any-secret",
                event("dingtalk")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void rejectsAnUnknownSynchronizer() {
        assertThatThrownBy(() -> service.accept("sync-unknown", SHARED_TOKEN,
                event("dingtalk")))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("sync-unknown");
    }

    @Test
    void rejectsAnInactiveSynchronizer() {
        targetStore.save(target("dingtalkSynchronizerService", "0", null));

        assertThatThrownBy(() -> service.accept(SYNCHRONIZER_ID, SHARED_TOKEN,
                event("dingtalk")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void rejectsAProviderThatDoesNotMatchTheConfiguredService() {
        assertThatThrownBy(() -> service.accept(SYNCHRONIZER_ID, SHARED_TOKEN,
                event("feishu")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("feishu");
    }

    @Test
    void rejectsAnUnsupportedProvider() {
        assertThatThrownBy(() -> service.accept(SYNCHRONIZER_ID, SHARED_TOKEN,
                event("scim")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("scim");
    }

    @Test
    void doesNotQueueTheSameSynchronizerTwice() {
        service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));
        service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));

        assertThat(submitted).hasSize(1);

        submitted.getFirst().run();

        service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));

        assertThat(submitted).hasSize(2);
    }

    @Test
    void rerunsAfterATriggerThatArrivesDuringTheRun() {
        boolean[] triggered = {false};
        doAnswer(invocation -> {
            if (!triggered[0]) {
                triggered[0] = true;
                service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));
            }
            return null;
        }).when(synchronizationService).execute(eq(SYNCHRONIZER_ID),
                eq(SyncMode.INCREMENTAL.name()), any(UserInfo.class));

        service.accept(SYNCHRONIZER_ID, SHARED_TOKEN, event("dingtalk"));
        assertThat(submitted).hasSize(1);

        submitted.getFirst().run();

        verify(synchronizationService, org.mockito.Mockito.times(2))
                .execute(eq(SYNCHRONIZER_ID), eq(SyncMode.INCREMENTAL.name()),
                        any(UserInfo.class));
        assertThat(submitted).hasSize(1);
    }

    @Test
    void masksTheTokenState() {
        SyncWebhookViews.WebhookTokenState state = service.tokenState(SYNCHRONIZER_ID, currentUser);

        assertThat(state.configured()).isTrue();
        assertThat(state.tokenMask()).isEqualTo("********");
        assertThat(state.tokenMask()).doesNotContain(SHARED_TOKEN);

        service.rotate(SYNCHRONIZER_ID, currentUser);

        assertThat(service.tokenState(SYNCHRONIZER_ID, currentUser).tokenMask())
                .isEqualTo("********");
    }

    @Test
    void reportsAnAbsentTokenWhenNeitherSourceIsConfigured() {
        SyncWebhookService withoutToken = new SyncWebhookService(targetStore,
                synchronizationService, "", recordingExecutor);

        SyncWebhookViews.WebhookTokenState state = withoutToken.tokenState(SYNCHRONIZER_ID,
                currentUser);

        assertThat(state.configured()).isFalse();
        assertThat(state.tokenMask()).isNull();
    }

    private SyncWebhookTarget target(String serviceName, String status, String tokenDigest) {
        return new SyncWebhookTarget(SYNCHRONIZER_ID, "1", serviceName, status, tokenDigest);
    }

    private static SyncWebhookViews.SyncEventRequest event(String provider) {
        return new SyncWebhookViews.SyncEventRequest(provider, "user.add", null);
    }

    private static final class InMemoryTargetStore implements SyncWebhookTargetStore {

        private final Map<String, SyncWebhookTarget> targets = new ConcurrentHashMap<>();

        private void save(SyncWebhookTarget target) {
            targets.put(target.id(), target);
        }

        @Override
        public SyncWebhookTarget find(String instId, String id) {
            SyncWebhookTarget target = targets.get(id);
            return target == null || !target.instId().equals(instId) ? null : target;
        }

        @Override
        public SyncWebhookTarget findById(String id) {
            return targets.get(id);
        }

        @Override
        public boolean saveTokenDigest(String instId, String id, String tokenDigest) {
            SyncWebhookTarget target = find(instId, id);
            if (target == null) {
                return false;
            }
            targets.put(id, new SyncWebhookTarget(target.id(), target.instId(),
                    target.service(), target.status(), tokenDigest));
            return true;
        }
    }
}