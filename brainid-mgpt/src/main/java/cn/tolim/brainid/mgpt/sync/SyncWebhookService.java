package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.mgpt.synchronization.SynchronizationApplicationService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class SyncWebhookService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SyncWebhookService.class);

    private static final String MASK = "********";

    private static final String ACTIVE_STATUS = "1";

    private static final int TOKEN_BYTES = 32;

    private final SyncWebhookTargetStore targetStore;
    private final SynchronizationApplicationService synchronizationService;
    private final String sharedToken;
    private final Executor executor;
    private final Set<String> queued = ConcurrentHashMap.newKeySet();
    private final Map<String, AtomicBoolean> rerunRequested = new ConcurrentHashMap<>();

    public SyncWebhookService(
            SyncWebhookTargetStore targetStore,
            SynchronizationApplicationService synchronizationService,
            @Value("${brainid.sync.webhook.token:}") String sharedToken,
            @Qualifier("syncWebhookExecutor") Executor executor) {
        this.targetStore = targetStore;
        this.synchronizationService = synchronizationService;
        this.sharedToken = sharedToken;
        this.executor = executor;
    }

    // A webhook call carries no console session, so the synchronizer row and its token are the
    // only identity; the institution is derived from the matched row, never from the caller.
    public SyncWebhookViews.SyncEventAccepted accept(String id, String token,
                                                     SyncWebhookViews.SyncEventRequest request) {
        SyncWebhookTarget target = requireTarget(id);
        requireToken(target, token);
        requireActive(target);
        SyncWebhookProvider provider = SyncWebhookProvider.parse(request.provider());
        requireProvider(target, provider);
        LOGGER.info("Synchronization event accepted, instId={}, synchronizerId={}, provider={},"
                        + " eventType={}",
                target.instId(), target.id(), provider.name().toLowerCase(Locale.ROOT),
                request.eventType());
        enqueue(target);
        return new SyncWebhookViews.SyncEventAccepted(true);
    }

    public SyncWebhookViews.WebhookTokenIssued rotate(String id, UserInfo currentUser) {
        SyncWebhookTarget target = requireTarget(id, currentUser);
        String token = generateToken();
        if (!targetStore.saveTokenDigest(target.instId(), target.id(), digest(token))) {
            throw new ConflictException("SYNC_WEBHOOK_TOKEN_SAVE_FAILED",
                    "Webhook token could not be stored for synchronizer " + id);
        }
        return new SyncWebhookViews.WebhookTokenIssued(target.id(), token);
    }

    public SyncWebhookViews.WebhookTokenState tokenState(String id, UserInfo currentUser) {
        SyncWebhookTarget target = requireTarget(id, currentUser);
        boolean configured = StringUtils.isNotBlank(target.tokenDigest())
                || StringUtils.isNotBlank(sharedToken);
        return new SyncWebhookViews.WebhookTokenState(target.id(), configured,
                configured ? MASK : null);
    }

    private SyncWebhookTarget requireTarget(String id) {
        SyncWebhookTarget target = targetStore.findById(id);
        if (target == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found: " + id);
        }
        return target;
    }

    private SyncWebhookTarget requireTarget(String id, UserInfo currentUser) {
        SyncWebhookTarget target = targetStore.find(currentUser.getInstId(), id);
        if (target == null) {
            throw new NotFoundException("SYNCHRONIZER_NOT_FOUND",
                    "Synchronizer was not found: " + id);
        }
        return target;
    }

    private void requireToken(SyncWebhookTarget target, String presented) {
        if (StringUtils.isBlank(presented)) {
            throw unauthorized();
        }
        if (StringUtils.isNotBlank(target.tokenDigest())) {
            if (!CryptoFacade.constantTimeEquals(target.tokenDigest(), digest(presented))) {
                throw unauthorized();
            }
            return;
        }
        if (StringUtils.isNotBlank(sharedToken)
                && CryptoFacade.constantTimeEquals(sharedToken, presented)) {
            return;
        }
        throw unauthorized();
    }

    private static void requireActive(SyncWebhookTarget target) {
        if (!ACTIVE_STATUS.equals(StringUtils.trimToEmpty(target.status()))) {
            throw new ConflictException("SYNCHRONIZER_INACTIVE",
                    "Synchronizer is not active: " + target.id());
        }
    }

    private static void requireProvider(SyncWebhookTarget target, SyncWebhookProvider provider) {
        if (!provider.matches(target.service())) {
            throw new ConflictException("SYNC_WEBHOOK_PROVIDER_MISMATCH",
                    "Synchronizer " + target.id() + " is not configured for provider "
                            + provider.name().toLowerCase(Locale.ROOT));
        }
    }

    private void enqueue(SyncWebhookTarget target) {
        if (!queued.add(target.id())) {
            // The running worker re-runs until no trigger arrived during the previous run.
            rerunFlag(target.id()).set(true);
        } else {
            executor.execute(() -> runUntilIdle(target));
        }
    }

    private void runUntilIdle(SyncWebhookTarget target) {
        while (true) {
            AtomicBoolean rerun = rerunFlag(target.id());
            rerun.set(false);
            runIncremental(target);
            if (rerun.get()) {
                continue;
            }
            queued.remove(target.id());
            // A trigger that arrived between the read and the removal found the queue occupied.
            if (!rerun.getAndSet(false)) {
                return;
            }
            if (!queued.add(target.id())) {
                rerun.set(true);
                return;
            }
        }
    }

    private void runIncremental(SyncWebhookTarget target) {
        try {
            synchronizationService.execute(target.id(), SyncMode.INCREMENTAL.name(),
                    scopeOf(target));
        } catch (RuntimeException exception) {
            // the queue owns this task, so this is the only place that can report the failed run
            LOGGER.error("Webhook triggered incremental synchronization failed, synchronizerId={}",
                    target.id(), exception);
        }
    }

    private AtomicBoolean rerunFlag(String id) {
        return rerunRequested.computeIfAbsent(id, ignored -> new AtomicBoolean());
    }

    // the queued run needs only the institution scope because a webhook call carries no console session
    private static UserInfo scopeOf(SyncWebhookTarget target) {
        UserInfo scope = new UserInfo();
        scope.setInstId(target.instId());
        return scope;
    }

    private static String generateToken() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    private static String digest(String token) {
        return CryptoFacade.digestHex("SHA-256", token.getBytes(StandardCharsets.UTF_8));
    }

    private static UnauthorizedException unauthorized() {
        return new UnauthorizedException("SYNC_WEBHOOK_TOKEN_INVALID",
                "The synchronization webhook token is missing or invalid");
    }
}