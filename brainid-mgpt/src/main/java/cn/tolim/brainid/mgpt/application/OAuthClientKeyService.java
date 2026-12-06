package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKey;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKeyRepository;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.OAuthClientKeyStatus;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OAuthClientKeyService {

    private final OAuthClientKeyRepository repository;

    private final AppsService appsService;

    private final Clock clock;

    @Autowired
    public OAuthClientKeyService(OAuthClientKeyRepository repository, AppsService appsService) {
        this(repository, appsService, Clock.systemUTC());
    }

    OAuthClientKeyService(OAuthClientKeyRepository repository, AppsService appsService,
                          Clock clock) {
        this.repository = repository;
        this.appsService = appsService;
        this.clock = clock;
    }

    public PageResult<OAuthClientKeyViews.Key> list(String appId, Integer page, Integer size,
                                                    UserInfo currentUser) {
        requireApplication(appId, currentUser);
        PageWindow window = PageWindow.of(page, size);
        long records = repository.count(currentUser.getInstId(), appId);
        List<OAuthClientKeyViews.Key> rows = repository.page(
                        currentUser.getInstId(), appId, window.offset(), window.size()).stream()
                .map(OAuthClientKeyService::view)
                .toList();
        return new PageResult<>(window.page(), window.size(), window.totalPages(records),
                records, rows);
    }

    public OAuthClientKeyViews.Key create(String appId, OAuthClientKeyViews.Create request,
                                          UserInfo currentUser) {
        requireApplication(appId, currentUser);
        String algorithm = canonicalAlgorithm(request.alg());
        String publicKey = readPublicKey(request.publicKey());
        Instant now = clock.instant();
        OAuthClientKey key = new OAuthClientKey(
                UUID.randomUUID().toString(),
                currentUser.getInstId(),
                appId,
                request.kid(),
                algorithm,
                publicKey,
                OAuthClientKeyStatus.ACTIVE,
                now,
                null);
        repository.insert(key);
        return view(key);
    }

    public OAuthClientKeyViews.Key disable(String appId, String keyId, UserInfo currentUser) {
        requireApplication(appId, currentUser);
        OAuthClientKey key = requireKey(appId, keyId, currentUser);
        Instant now = clock.instant();
        if (!repository.updateStatus(currentUser.getInstId(), appId, keyId,
                OAuthClientKeyStatus.DISABLED, now)) {
            throw new NotFoundException("CLIENT_KEY_NOT_FOUND",
                    "Client key was not found: " + keyId);
        }
        return new OAuthClientKeyViews.Key(key.id(), key.kid(), key.alg(),
                OAuthClientKeyStatus.DISABLED.name(), key.createdDate().toString(), now.toString());
    }

    public void delete(String appId, String keyId, UserInfo currentUser) {
        requireApplication(appId, currentUser);
        requireKey(appId, keyId, currentUser);
        if (!repository.delete(currentUser.getInstId(), appId, keyId)) {
            throw new NotFoundException("CLIENT_KEY_NOT_FOUND",
                    "Client key was not found: " + keyId);
        }
    }

    private OAuthClientKey requireKey(String appId, String keyId, UserInfo currentUser) {
        return repository.find(currentUser.getInstId(), appId, keyId)
                .orElseThrow(() -> new NotFoundException("CLIENT_KEY_NOT_FOUND",
                        "Client key was not found: " + keyId));
    }

    private void requireApplication(String appId, UserInfo currentUser) {
        Apps application = appsService.get(appId);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "Application not found: " + appId);
        }
    }

    private static String canonicalAlgorithm(String algorithm) {
        try {
            return RsaSignatureFacade.canonicalAlgorithm(algorithm);
        } catch (CryptoUnavailableException exception) {
            throw new ValidationException("CLIENT_KEY_INVALID",
                    "The client key algorithm is not supported", exception);
        }
    }

    private static String readPublicKey(String publicKey) {
        try {
            return RsaSignatureFacade.publicKeyPem(RsaSignatureFacade.readPublicKey(publicKey));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("CLIENT_KEY_INVALID",
                    "The client key is not a usable RSA public key", exception);
        }
    }

    private static OAuthClientKeyViews.Key view(OAuthClientKey key) {
        return new OAuthClientKeyViews.Key(
                key.id(),
                key.kid(),
                key.alg(),
                key.status().name(),
                key.createdDate() == null ? null : key.createdDate().toString(),
                key.modifiedDate() == null ? null : key.modifiedDate().toString());
    }
}