package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jose.PublicJwks;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyAlgorithm;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class SigningKeysApplicationService {

    private static final String TOPIC = "signing_key";
    private static final SigningKeyAlgorithm DEFAULT_ALGORITHM = SigningKeyAlgorithm.RS256;
    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final SigningKeyRepository repository;
    private final PasswordReciprocal secretCipher;
    private final HistorySystemLogsService systemLogsService;
    private final Clock clock;
    private final Object stateLock = new Object();

    public SigningKeysApplicationService(SigningKeyRepository repository,
                                         PasswordReciprocal secretCipher,
                                         HistorySystemLogsService systemLogsService,
                                         Clock clock) {
        this.repository = repository;
        this.secretCipher = secretCipher;
        this.systemLogsService = systemLogsService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<SigningKeyViews.SigningKeyView> page(Integer page, Integer size,
                                                           UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long records = repository.count(currentUser.getInstId());
        List<SigningKeyViews.SigningKeyView> rows = repository
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(SigningKeysApplicationService::view)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional
    public SigningKeyViews.SigningKeyView generate(SigningKeyViews.GenerateRequest request,
                                                   UserInfo currentUser) {
        SigningKeyPurpose purpose = SigningKeyPurpose.fromValue(request.purpose());
        SigningKeyAlgorithm algorithm = SigningKeyAlgorithm.fromValue(request.algorithm());
        String name = request.name().trim();
        synchronized (stateLock) {
            requireNameAvailable(currentUser.getInstId(), purpose, name);
            SigningKey created = createKey(currentUser, name, purpose, algorithm,
                    repository.findActive(currentUser.getInstId(), purpose) == null);
            audit(ConstsAct.CREATE, "Signing key generated: " + name, created, currentUser);
            return view(created);
        }
    }

    @Transactional
    public SigningKeyViews.SigningKeyView activate(String id, UserInfo currentUser) {
        synchronized (stateLock) {
            SigningKey key = require(id, currentUser);
            if (key.status() == SigningKeyStatus.REVOKED) {
                throw new ConflictException("SIGNING_KEY_REVOKED",
                        "Signing key " + key.name() + " is revoked and cannot be activated");
            }
            if (key.status() == SigningKeyStatus.ACTIVE) {
                throw new ConflictException("SIGNING_KEY_ALREADY_ACTIVE",
                        "Signing key " + key.name() + " is already active");
            }
            Instant now = clock.instant();
            repository.retireActive(currentUser.getInstId(), key.purpose(), now);
            if (!repository.activate(currentUser.getInstId(), id, now)) {
                throw new ConflictException("SIGNING_KEY_STATE_CONFLICT",
                        "Signing key " + key.name() + " is no longer retired and was not activated");
            }
            SigningKey activated = require(id, currentUser);
            audit(ConstsAct.UPDATE, "Signing key activated: " + activated.name(), activated,
                    currentUser);
            return view(activated);
        }
    }

    @Transactional
    public SigningKeyViews.SigningKeyView retire(String id, UserInfo currentUser) {
        synchronized (stateLock) {
            SigningKey key = require(id, currentUser);
            Instant now = clock.instant();
            if (!repository.retire(currentUser.getInstId(), id, now)) {
                throw new ConflictException("SIGNING_KEY_NOT_ACTIVE",
                        "Signing key " + key.name() + " is " + key.status().value()
                                + " and cannot be retired");
            }
            SigningKey retired = require(id, currentUser);
            audit(ConstsAct.UPDATE, "Signing key retired: " + retired.name(), retired, currentUser);
            return view(retired);
        }
    }

    @Transactional
    public SigningKeyViews.SigningKeyView rotate(SigningKeyViews.RotateRequest request,
                                                 UserInfo currentUser) {
        SigningKeyPurpose purpose = SigningKeyPurpose.fromValue(request.purpose());
        synchronized (stateLock) {
            SigningKey current = repository.findActive(currentUser.getInstId(), purpose);
            SigningKeyAlgorithm algorithm = StringUtils.isBlank(request.algorithm())
                    ? defaultAlgorithm(current)
                    : SigningKeyAlgorithm.fromValue(request.algorithm());
            String name = StringUtils.isBlank(request.name())
                    ? purpose.value() + "-" + ID_GENERATOR.generate()
                    : request.name().trim();
            requireNameAvailable(currentUser.getInstId(), purpose, name);
            SigningKey rotated = createKey(currentUser, name, purpose, algorithm, current == null);
            if (current != null) {
                Instant now = clock.instant();
                repository.retireActive(currentUser.getInstId(), purpose, now);
                if (!repository.activate(currentUser.getInstId(), rotated.id(), now)) {
                    throw new ConflictException("SIGNING_KEY_STATE_CONFLICT",
                            "Signing key " + rotated.name() + " was not activated during rotation");
                }
                rotated = require(rotated.id(), currentUser);
            }
            audit(ConstsAct.UPDATE,
                    "Signing keys rotated for purpose " + purpose.value() + ": " + rotated.name(),
                    rotated, currentUser);
            return view(rotated);
        }
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        synchronized (stateLock) {
            SigningKey key = require(id, currentUser);
            if (!repository.delete(currentUser.getInstId(), id)) {
                throw new ConflictException("SIGNING_KEY_DELETE_CONFLICT",
                        "Signing key " + key.name() + " is " + key.status().value()
                                + " and can only be deleted when retired or revoked");
            }
            audit(ConstsAct.DELETE, "Signing key deleted: " + key.name(), key, currentUser);
        }
    }

    @Transactional(readOnly = true)
    public SigningKeyViews.Jwks jwks(String purposeValue, UserInfo currentUser) {
        SigningKeyPurpose purpose = SigningKeyPurpose.fromValue(purposeValue);
        List<SigningKeyViews.Jwk> keys = repository
                .findPublished(currentUser.getInstId(), purpose)
                .stream()
                .map(key -> SigningKeyViews.Jwk.from(PublicJwks.publicJwk(
                        key.publicKey(), key.id(), key.algorithm().name())))
                .toList();
        return new SigningKeyViews.Jwks(keys);
    }

    private SigningKeyAlgorithm defaultAlgorithm(SigningKey current) {
        return current == null ? DEFAULT_ALGORITHM : current.algorithm();
    }

    private SigningKey createKey(UserInfo currentUser, String name, SigningKeyPurpose purpose,
                                 SigningKeyAlgorithm algorithm, boolean active) {
        Instant now = clock.instant();
        CryptoFacade.GeneratedKeyPair keyPair =
                CryptoFacade.generateSigningKeyPair(algorithm.name());
        SigningKey key = new SigningKey(
                ID_GENERATOR.generate(),
                currentUser.getInstId(),
                name,
                purpose,
                algorithm,
                keyPair.publicKeyPem(),
                secretCipher.encode(keyPair.privateKeyPem()),
                active ? SigningKeyStatus.ACTIVE : SigningKeyStatus.RETIRED,
                currentUser.getUsername(),
                now,
                active ? now : null,
                null);
        return repository.insert(key);
    }

    private void requireNameAvailable(String instId, SigningKeyPurpose purpose, String name) {
        if (repository.findByName(instId, purpose, name) != null) {
            throw new ConflictException("SIGNING_KEY_NAME_EXISTS",
                    "A signing key named " + name + " already exists for purpose "
                            + purpose.value());
        }
    }

    private SigningKey require(String id, UserInfo currentUser) {
        SigningKey key = repository.find(currentUser.getInstId(), id);
        if (key == null) {
            throw new NotFoundException("SIGNING_KEY_NOT_FOUND",
                    "Signing key was not found: " + id);
        }
        return key;
    }

    private void audit(String action, String message, SigningKey key, UserInfo currentUser) {
        systemLogsService.insert(TOPIC, message, action, ConstsActResult.SUCCESS, currentUser,
                view(key));
    }

    private static SigningKeyViews.SigningKeyView view(SigningKey key) {
        return new SigningKeyViews.SigningKeyView(
                key.id(),
                key.name(),
                key.purpose().value(),
                key.algorithm().name(),
                key.publicKey(),
                PublicJwks.fingerprint(key.publicKey()),
                key.status().value(),
                key.createdBy(),
                key.createdDate(),
                key.activatedDate(),
                key.retiredDate());
    }
}