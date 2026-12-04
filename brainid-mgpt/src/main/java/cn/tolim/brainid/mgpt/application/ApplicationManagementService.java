package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.application.manifest.ApplicationManifestSyncService;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsAdapters;
import cn.tolim.brainid.communal.data.apps.service.AppsAdaptersService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Service
public class ApplicationManagementService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApplicationManagementService.class);
    private static final String MASK = "********";

    private final AppsService appsService;
    private final AppsAdaptersService adaptersService;
    private final FileUploadService fileUploadService;
    private final PasswordReciprocal passwordReciprocal;
    private final AdminDtoMapper dtoMapper;
    private final ApplicationSecretGenerator secretGenerator;
    private final AuthorizationVersionService versionService;
    private final HistorySystemLogsService systemLogsService;
    private final ApplicationManifestSyncService manifestSyncService;

    public ApplicationManagementService(AppsService appsService,
                                        AppsAdaptersService adaptersService,
                                        FileUploadService fileUploadService,
                                        PasswordReciprocal passwordReciprocal,
                                        AdminDtoMapper dtoMapper,
                                        ApplicationSecretGenerator secretGenerator,
                                        AuthorizationVersionService versionService,
                                        HistorySystemLogsService systemLogsService,
                                        ApplicationManifestSyncService manifestSyncService) {
        this.appsService = appsService;
        this.adaptersService = adaptersService;
        this.fileUploadService = fileUploadService;
        this.passwordReciprocal = passwordReciprocal;
        this.dtoMapper = dtoMapper;
        this.secretGenerator = secretGenerator;
        this.versionService = versionService;
        this.systemLogsService = systemLogsService;
        this.manifestSyncService = manifestSyncService;
    }

    public ApplicationDto initialize() {
        Apps application = new Apps();
        application.setId(application.generateId());
        application.setProtocol(cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols.BASIC);
        application.setSecret(secretGenerator.random(32));
        return toView(application);
    }

    public PageResult<ApplicationDto> fetch(ApplicationQuery query, UserInfo currentUser) {
        Apps filter = dtoMapper.entity(query, Apps.class);
        filter.setInstId(currentUser.getInstId());
        return PageResult.from(appsService.fetchPageResults(filter), application -> {
            application.transIconBase64();
            application.setSecret(null);
            application.setSharedPassword(null);
            return toView(application);
        });
    }

    public boolean hasApplication(ApplicationQuery query, UserInfo currentUser) {
        Apps filter = dtoMapper.entity(query, Apps.class);
        filter.setInstId(currentUser.getInstId());
        return !appsService.query(filter).isEmpty();
    }

    public ApplicationDto get(String id, UserInfo currentUser) {
        Apps application = requireApplication(id, currentUser);
        application.transIconBase64();
        application.setSecret(maskSecret(application.getSecret()));
        application.setSharedPassword(maskSecret(application.getSharedPassword()));
        return toView(application);
    }

    @Transactional
    public void create(ApplicationDto request, UserInfo currentUser) {
        Apps application = dtoMapper.entity(request, Apps.class);
        if (request.status() == null) {
            application.setStatus(1);
        }
        application.setAccessMode(AccessMode.RESTRICTED.name());
        application.setDataDefault(DataDefault.NONE.name());
        transform(application, true, true, currentUser);
        application.setInstId(currentUser.getInstId());
        if (!appsService.insert(application)) {
            throw new IllegalStateException("Application could not be inserted: " + application.getId());
        }
        versionService.bumpAll(currentUser.getInstId(), application.getId());
        systemLogsService.insert(ConstsEntryType.APPLICATION, application,
                ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
        scheduleManifestSync(application, currentUser);
    }

    @Transactional
    public void update(ApplicationDto request, UserInfo currentUser) {
        Apps existing = requireApplication(request.id(), currentUser);
        Apps application = dtoMapper.entity(request, Apps.class);
        boolean secretSupplied = isSecretSupplied(application.getSecret());
        boolean sharedPasswordSupplied =
                isSecretSupplied(application.getSharedPassword());
        if (!secretSupplied) {
            application.setSecret(existing.getSecret());
        }
        if (!sharedPasswordSupplied) {
            application.setSharedPassword(existing.getSharedPassword());
        }
        if (request.status() == null) {
            application.setStatus(existing.getStatus());
        }
        application.setAccessMode(existing.getAccessMode());
        application.setDataDefault(existing.getDataDefault());
        transform(application, sharedPasswordSupplied, secretSupplied, currentUser);
        application.setInstId(currentUser.getInstId());
        if (!appsService.update(application)) {
            throw new IllegalStateException("Application could not be updated: " + application.getId());
        }
        appsService.invalidate(application.getId());
        versionService.bumpTenant(currentUser.getInstId());
        systemLogsService.insert(ConstsEntryType.APPLICATION, application,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
        scheduleManifestSync(application, currentUser);
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            requireApplication(id, currentUser);
        }
        if (!appsService.deleteBatch(ids)) {
            throw new IllegalStateException("Applications could not be deleted");
        }
        ids.forEach(appsService::invalidate);
        versionService.bumpTenant(currentUser.getInstId());
        systemLogsService.insert(ConstsEntryType.APPLICATION, ids,
                ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
    }

    @Transactional
    public ApplicationAccessModeResponse updateAccessMode(
            String id, AccessMode mode, UserInfo currentUser) {
        if (mode == null) {
            throw new ValidationException("APPLICATION_ACCESS_MODE_REQUIRED",
                    "An access mode is required");
        }
        Apps application = requireApplication(id, currentUser);
        application.setAccessMode(mode.name());
        if (!appsService.updateApp(application)) {
            throw new IllegalStateException(
                    "Application access mode could not be updated: " + id);
        }
        appsService.invalidate(id);
        versionService.bumpApp(currentUser.getInstId(), id);
        systemLogsService.insert(ConstsEntryType.APPLICATION, application,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
        return new ApplicationAccessModeResponse(id, mode);
    }

    @Transactional
    public void updateExtendAttribute(ApplicationDto request, UserInfo currentUser) {
        requireApplication(request.id(), currentUser);
        Apps application = dtoMapper.entity(request, Apps.class);
        if (!appsService.updateExtendAttr(application)) {
            throw new IllegalStateException("Application extend attributes could not be updated");
        }
        appsService.invalidate(application.getId());
        versionService.bumpTenant(currentUser.getInstId());
        systemLogsService.insert(ConstsEntryType.APPLICATION, application,
                ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
    }

    private void scheduleManifestSync(Apps application, UserInfo currentUser) {
        if (StringUtils.isBlank(application.getLoginUrl())) {
            return;
        }
        String appId = application.getId();
        String instId = currentUser.getInstId();
        String actorId = currentUser.getId();
        Runnable sync = () -> {
            try {
                manifestSyncService.sync(appId, instId, actorId);
            } catch (RuntimeException exception) {
                LOGGER.warn(
                        "Application manifest sync failed: appId={}, instId={}",
                        appId,
                        instId,
                        exception);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sync.run();
                        }
                    });
        } else {
            sync.run();
        }
    }

    public String generateSecret(String type, String id) {
        String normalized = type.toLowerCase(java.util.Locale.ROOT);
        return switch (normalized) {
            case "des", "desede", "blowfish" -> throw new ValidationException(
                    "CRYPTO_ALGORITHM_PROHIBITED",
                    "Algorithm is prohibited for new application secrets: " + type);
            case "aes" -> secretGenerator.random(32);
            case "rs256", "rs384", "rs512", "rsa1_5", "rsa_oaep", "rsa-oaep-256" ->
                    throw new ValidationException(
                            "CRYPTO_KEYGEN_UNAVAILABLE",
                            "Managed RSA JWK export is unavailable: " + type);
            case "hs256" -> symmetricJwk("HS256", id, KeyUse.SIGNATURE, 32);
            case "hs384" -> symmetricJwk("HS384", id, KeyUse.SIGNATURE, 48);
            case "hs512" -> symmetricJwk("HS512", id, KeyUse.SIGNATURE, 64);
            case "a128kw" -> symmetricJwk("A128KW", id, KeyUse.ENCRYPTION, 16);
            case "a192kw" -> symmetricJwk("A192KW", id, KeyUse.ENCRYPTION, 24);
            case "a256kw" -> symmetricJwk("A256KW", id, KeyUse.ENCRYPTION, 32);
            case "a128gcmkw" -> symmetricJwk("A128GCMKW", id, KeyUse.ENCRYPTION, 16);
            case "a192gcmkw" -> symmetricJwk("A192GCMKW", id, KeyUse.ENCRYPTION, 24);
            case "a256gcmkw" -> symmetricJwk("A256GCMKW", id, KeyUse.ENCRYPTION, 32);
            default -> secretGenerator.random(16);
        };
    }

    public PageResult<AdapterDto> fetchAdapters(AdapterQuery query) {
        AppsAdapters filter = dtoMapper.entity(query, AppsAdapters.class);
        return PageResult.from(adaptersService.fetchPageResults(filter), this::toAdapterView);
    }

    public boolean hasAdapter(AdapterQuery query) {
        return !adaptersService.query(dtoMapper.entity(query, AppsAdapters.class)).isEmpty();
    }

    public AdapterDto getAdapter(String id) {
        AppsAdapters adapter = adaptersService.get(id);
        if (adapter == null) {
            throw new NotFoundException("ADAPTER_NOT_FOUND", "Adapter not found: " + id);
        }
        return toAdapterView(adapter);
    }

    public void createAdapter(AdapterDto request) {
        AppsAdapters adapter = dtoMapper.entity(request, AppsAdapters.class);
        if (!adaptersService.insert(adapter)) {
            throw new IllegalStateException("Adapter could not be inserted: " + adapter.getId());
        }
    }

    public void updateAdapter(AdapterDto request) {
        AppsAdapters adapter = dtoMapper.entity(request, AppsAdapters.class);
        if (!adaptersService.update(adapter)) {
            throw new IllegalStateException("Adapter could not be updated: " + adapter.getId());
        }
    }

    public void deleteAdapters(List<String> ids) {
        if (!adaptersService.deleteBatch(ids)) {
            throw new IllegalStateException("Adapters could not be deleted");
        }
    }

    private Apps requireApplication(String id, UserInfo currentUser) {
        Apps application = appsService.get(id);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "Application not found: " + id);
        }
        return application;
    }

    private void transform(Apps application, boolean encodeSharedPassword,
                           boolean encodeSecret, UserInfo currentUser) {
        if (encodeSharedPassword && StringUtils.isNotBlank(application.getSharedPassword())) {
            application.setSharedPassword(passwordReciprocal.encode(application.getSharedPassword()));
        }
        if (encodeSecret && StringUtils.isNotBlank(application.getSecret())) {
            application.setSecret(passwordReciprocal.encode(application.getSecret()));
        }
        if (StringUtils.isNotBlank(application.getIconId())) {
            FileUpload upload = fileUploadService.get(
                    application.getIconId(), currentUser.getInstId());
            if (upload == null
                    || !currentUser.getUsername().equals(upload.getCreatedBy())) {
                throw new NotFoundException("UPLOAD_NOT_FOUND",
                        "Application icon upload not found: " + application.getIconId());
            }
            application.setIcon(upload.getUploaded());
            fileUploadService.delete(application.getIconId(), currentUser.getInstId());
        }
    }

    private String maskSecret(String value) {
        return StringUtils.isBlank(value) ? value : MASK;
    }

    private boolean isSecretSupplied(String value) {
        return StringUtils.isNotBlank(value) && !MASK.equals(value);
    }

    private ApplicationDto toView(Apps application) {
        return dtoMapper.view(application, ApplicationDto.class);
    }

    private AdapterDto toAdapterView(AppsAdapters adapter) {
        return dtoMapper.view(adapter, AdapterDto.class);
    }

    private String symmetricJwk(String algorithm, String id, KeyUse use, int keyBytes) {
        OctetSequenceKey.Builder builder = new OctetSequenceKey.Builder(
                Base64URL.encode(CryptoFacade.randomBytes(keyBytes)))
                .keyID(id + (use == KeyUse.SIGNATURE ? "_sig" : "_enc"))
                .keyUse(use);
        if (use == KeyUse.SIGNATURE) {
            builder.algorithm(new JWSAlgorithm(algorithm));
        } else {
            builder.algorithm(new JWEAlgorithm(algorithm));
        }
        OctetSequenceKey key = builder.build();
        return key.toJSONString();
    }

}
