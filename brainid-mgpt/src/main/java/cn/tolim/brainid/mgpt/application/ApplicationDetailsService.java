package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.apps.entity.AppsExtendedApiDetails;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.apps.entity.AppsOAuth20Details;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsJwtDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.apps.service.AppsTokenBasedDetailsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.NoSuchClientException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.client.JdbcClientDetailsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ApplicationDetailsService {

    private static final String MASK = "********";

    private final AppsService appsService;
    private final AppsCasDetailsService casDetailsService;
    private final AppsFormBasedDetailsService formBasedDetailsService;
    private final AppsJwtDetailsService jwtDetailsService;
    private final AppsTokenBasedDetailsService tokenBasedDetailsService;
    private final JdbcClientDetailsService clientDetailsService;
    private final FileUploadService fileUploadService;
    private final PasswordReciprocal passwordReciprocal;
    private final AdminDtoMapper dtoMapper;
    private final ApplicationSecretGenerator secretGenerator;
    private final AuthorizationVersionService versionService;
    private final HistorySystemLogsService systemLogsService;

    public ApplicationDetailsService(AppsService appsService,
                                     AppsCasDetailsService casDetailsService,
                                     AppsFormBasedDetailsService formBasedDetailsService,
                                     AppsJwtDetailsService jwtDetailsService,
                                     AppsTokenBasedDetailsService tokenBasedDetailsService,
                                     JdbcClientDetailsService clientDetailsService,
                                     FileUploadService fileUploadService,
                                     PasswordReciprocal passwordReciprocal,
                                     AdminDtoMapper dtoMapper,
                                     ApplicationSecretGenerator secretGenerator,
                                     AuthorizationVersionService versionService,
                                     HistorySystemLogsService systemLogsService) {
        this.appsService = appsService;
        this.casDetailsService = casDetailsService;
        this.formBasedDetailsService = formBasedDetailsService;
        this.jwtDetailsService = jwtDetailsService;
        this.tokenBasedDetailsService = tokenBasedDetailsService;
        this.clientDetailsService = clientDetailsService;
        this.fileUploadService = fileUploadService;
        this.passwordReciprocal = passwordReciprocal;
        this.dtoMapper = dtoMapper;
        this.secretGenerator = secretGenerator;
        this.versionService = versionService;
        this.systemLogsService = systemLogsService;
    }

    public ApplicationDetailsDto initialize(ApplicationProtocol protocol) {
        Apps details = switch (protocol) {
            case CAS -> new AppsCasDetails();
            case EXTENDED_API -> new AppsExtendedApiDetails();
            case FORM_BASED -> new AppsFormBasedDetails();
            case JWT -> new AppsJwtDetails();
            case OAUTH20 -> new AppsOAuth20Details();
            case TOKEN_BASED -> new AppsTokenBasedDetails();
        };
        details.setId(details.generateId());
        details.setProtocol(protocolValue(protocol));
        details.setSecret(secretGenerator.random(
                protocol == ApplicationProtocol.TOKEN_BASED ? 32 : 24));
        if (details instanceof AppsOAuth20Details oauth) {
            oauth.setClientId(oauth.getId());
            oauth.setClientSecret(oauth.getSecret());
        }
        if (details instanceof AppsTokenBasedDetails token) {
            token.setAlgorithmKey(token.getSecret());
            token.setUserPropertys("userPropertys");
        }
        if (details instanceof AppsJwtDetails jwt) {
            jwt.setUserPropertys("userPropertys");
        }
        return toView(details);
    }

    public ApplicationDetailsDto get(ApplicationProtocol protocol, String id,
                                     UserInfo currentUser) {
        Apps application = requireApplication(id, currentUser);
        Apps details = switch (protocol) {
            case CAS -> requireDetails(casDetailsService.get(id, false), id);
            case EXTENDED_API -> application;
            case FORM_BASED -> requireDetails(formBasedDetailsService.get(id, false), id);
            case JWT -> requireDetails(jwtDetailsService.get(id, false), id);
            case OAUTH20 -> oauthDetails(id, application);
            case TOKEN_BASED -> requireDetails(tokenBasedDetailsService.get(id, false), id);
        };
        mask(details, protocol);
        details.transIconBase64();
        return toView(details);
    }

    @Transactional
    public void create(ApplicationProtocol protocol, ApplicationDetailsDto request,
                       UserInfo currentUser) {
        Apps details = toDetails(protocol, request);
        if (request.status() == null) {
            details.setStatus(1);
        }
        details.setAccessMode(AccessMode.RESTRICTED.name());
        details.setDataDefault(DataDefault.NONE.name());
        transform(details, true, true, currentUser);
        if (details instanceof AppsTokenBasedDetails token) {
            token.setAlgorithmKey(token.getSecret());
        }
        details.setInstId(currentUser.getInstId());
        if (protocol == ApplicationProtocol.OAUTH20) {
            createOAuthClient((AppsOAuth20Details) details, request.secret());
        }
        if (insertProtocolDetails(protocol, details) && appsService.insertApp(details)) {
            versionService.bumpAll(currentUser.getInstId(), details.getId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, details,
                    ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("Application details could not be created");
    }

    @Transactional
    public void update(ApplicationProtocol protocol, ApplicationDetailsDto request,
                       UserInfo currentUser) {
        Apps existing = requireApplication(request.id(), currentUser);
        Apps details = toDetails(protocol, request);
        boolean secretSupplied = isSecretSupplied(details.getSecret());
        boolean sharedPasswordSupplied =
                isSecretSupplied(details.getSharedPassword());
        if (!secretSupplied) {
            details.setSecret(existing.getSecret());
        }
        if (!sharedPasswordSupplied) {
            details.setSharedPassword(existing.getSharedPassword());
        }
        if (request.status() == null) {
            details.setStatus(existing.getStatus());
        }
        transform(details, sharedPasswordSupplied, secretSupplied, currentUser);
        if (details instanceof AppsTokenBasedDetails token) {
            preserveOrEncodeAlgorithmKey(token, request);
        }
        if (details instanceof AppsJwtDetails jwt) {
            preserveJwtKeys(jwt, request);
        }
        if (details instanceof AppsOAuth20Details oauth) {
            preserveOAuthKeys(oauth, request, existing);
        }
        details.setInstId(currentUser.getInstId());
        if (protocol == ApplicationProtocol.OAUTH20) {
            updateOAuthClient((AppsOAuth20Details) details, request.secret(),
                    secretSupplied);
        }
        if (updateProtocolDetails(protocol, details) && appsService.updateApp(details)) {
            appsService.invalidate(details.getId());
            versionService.bumpTenant(currentUser.getInstId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, details,
                    ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("Application details could not be updated");
    }

    @Transactional
    public void delete(ApplicationProtocol protocol, List<String> ids,
                       UserInfo currentUser) {
        for (String id : ids) {
            requireApplication(id, currentUser);
        }
        if (protocol == ApplicationProtocol.OAUTH20) {
            for (String id : ids) {
                clientDetailsService.removeClientDetails(id);
            }
        }
        if (deleteProtocolDetails(protocol, ids) && appsService.deleteBatch(ids)) {
            ids.forEach(appsService::invalidate);
            versionService.bumpTenant(currentUser.getInstId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, ids,
                    ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("Application details could not be deleted");
    }

    private Apps toDetails(ApplicationProtocol protocol, ApplicationDetailsDto request) {
        return switch (protocol) {
            case CAS -> dtoMapper.entity(request, AppsCasDetails.class);
            case EXTENDED_API -> dtoMapper.entity(request, AppsExtendedApiDetails.class);
            case FORM_BASED -> dtoMapper.entity(request, AppsFormBasedDetails.class);
            case JWT -> dtoMapper.entity(request, AppsJwtDetails.class);
            case OAUTH20 -> dtoMapper.entity(request, AppsOAuth20Details.class);
            case TOKEN_BASED -> dtoMapper.entity(request, AppsTokenBasedDetails.class);
        };
    }

    private boolean insertProtocolDetails(ApplicationProtocol protocol, Apps details) {
        return switch (protocol) {
            case CAS -> casDetailsService.insert((AppsCasDetails) details);
            case EXTENDED_API -> true;
            case FORM_BASED -> formBasedDetailsService.insert((AppsFormBasedDetails) details);
            case JWT -> jwtDetailsService.insert((AppsJwtDetails) details);
            case OAUTH20 -> true;
            case TOKEN_BASED -> tokenBasedDetailsService.insert((AppsTokenBasedDetails) details);
        };
    }

    private boolean updateProtocolDetails(ApplicationProtocol protocol, Apps details) {
        return switch (protocol) {
            case CAS -> casDetailsService.update((AppsCasDetails) details);
            case EXTENDED_API -> true;
            case FORM_BASED -> formBasedDetailsService.update((AppsFormBasedDetails) details);
            case JWT -> jwtDetailsService.update((AppsJwtDetails) details);
            case OAUTH20 -> true;
            case TOKEN_BASED -> tokenBasedDetailsService.update((AppsTokenBasedDetails) details);
        };
    }

    private boolean deleteProtocolDetails(ApplicationProtocol protocol, List<String> ids) {
        return switch (protocol) {
            case CAS -> casDetailsService.deleteBatch(ids);
            case EXTENDED_API -> true;
            case FORM_BASED -> formBasedDetailsService.deleteBatch(ids);
            case JWT -> jwtDetailsService.deleteBatch(ids);
            case OAUTH20 -> true;
            case TOKEN_BASED -> tokenBasedDetailsService.deleteBatch(ids);
        };
    }

    private void createOAuthClient(AppsOAuth20Details details, String rawSecret) {
        if (ConstsProtocols.OAUTH21.equalsIgnoreCase(details.getProtocol())) {
            details.setPkce(OAuth2Constants.PKCE_TYPE.PKCE_TYPE_YES);
        }
        // JdbcClientDetailsService encodes client secrets before storage. Pass the
        // raw value here so the client row is encoded exactly once.
        details.setClientSecret(rawSecret);
        clientDetailsService.addClientDetails(details.clientDetailsRowMapper());
    }

    private void updateOAuthClient(AppsOAuth20Details details, String rawSecret,
                                   boolean secretSupplied) {
        if (ConstsProtocols.OAUTH21.equalsIgnoreCase(details.getProtocol())) {
            details.setPkce(OAuth2Constants.PKCE_TYPE.PKCE_TYPE_YES);
        }
        details.setClientSecret(rawSecret);
        clientDetailsService.updateClientDetails(details.clientDetailsRowMapper());
        if (secretSupplied) {
            clientDetailsService.updateClientSecret(details.getId(), rawSecret);
        }
    }

    private AppsOAuth20Details oauthDetails(String id, Apps application) {
        try {
            BaseClientDetails clientDetails =
                    (BaseClientDetails) clientDetailsService.loadClientByClientId(id, false);
            if (clientDetails == null) {
                throw new NotFoundException("OAUTH_CLIENT_NOT_FOUND",
                        "OAuth client not found: " + id);
            }
            AppsOAuth20Details details = AppsOAuth20Details.build(application, clientDetails);
            details.setSecret(application.getSecret());
            details.setClientSecret(application.getSecret());
            return details;
        } catch (NoSuchClientException exception) {
            throw new NotFoundException("OAUTH_CLIENT_NOT_FOUND",
                    "OAuth client not found: " + id, exception);
        }
    }

    private void transform(Apps details, boolean encodeSharedPassword,
                           boolean encodeSecret, UserInfo currentUser) {
        if (encodeSharedPassword && StringUtils.isNotBlank(details.getSharedPassword())) {
            details.setSharedPassword(passwordReciprocal.encode(details.getSharedPassword()));
        }
        if (encodeSecret && StringUtils.isNotBlank(details.getSecret())) {
            details.setSecret(passwordReciprocal.encode(details.getSecret()));
        }
        if (StringUtils.isNotBlank(details.getIconId())) {
            FileUpload upload = fileUploadService.get(
                    details.getIconId(), currentUser.getInstId());
            if (upload == null
                    || !currentUser.getUsername().equals(upload.getCreatedBy())) {
                throw new NotFoundException("UPLOAD_NOT_FOUND",
                        "Application icon upload not found: " + details.getIconId());
            }
            details.setIcon(upload.getUploaded());
            fileUploadService.delete(details.getIconId(), currentUser.getInstId());
        }
    }

    private void mask(Apps details, ApplicationProtocol protocol) {
        details.setSecret(maskSecret(details.getSecret()));
        details.setSharedPassword(maskSecret(details.getSharedPassword()));
        if (protocol == ApplicationProtocol.TOKEN_BASED
                && details instanceof AppsTokenBasedDetails token) {
            token.setAlgorithmKey(maskSecret(token.getAlgorithmKey()));
        }
        if (protocol == ApplicationProtocol.JWT
                && details instanceof AppsJwtDetails jwt) {
            jwt.setAlgorithmKey(maskSecret(jwt.getAlgorithmKey()));
            jwt.setSignatureKey(maskSecret(jwt.getSignatureKey()));
        }
        if (protocol == ApplicationProtocol.OAUTH20
                && details instanceof AppsOAuth20Details oauth) {
            oauth.setClientSecret(maskSecret(oauth.getClientSecret()));
            oauth.setAlgorithmKey(maskSecret(oauth.getAlgorithmKey()));
            oauth.setSignatureKey(maskSecret(oauth.getSignatureKey()));
        }
    }

    private void preserveOrEncodeAlgorithmKey(AppsTokenBasedDetails token,
                                              ApplicationDetailsDto request) {
        if (isSecretSupplied(request.algorithmKey())) {
            token.setAlgorithmKey(passwordReciprocal.encode(request.algorithmKey()));
            return;
        }
        AppsTokenBasedDetails existing = tokenBasedDetailsService.get(
                request.id(), false);
        if (existing != null) {
            token.setAlgorithmKey(existing.getAlgorithmKey());
        }
    }

    private void preserveJwtKeys(AppsJwtDetails jwt, ApplicationDetailsDto request) {
        AppsJwtDetails existing = jwtDetailsService.get(request.id(), false);
        if (existing == null) {
            return;
        }
        if (!isSecretSupplied(request.algorithmKey())) {
            jwt.setAlgorithmKey(existing.getAlgorithmKey());
        }
        if (!isSecretSupplied(request.signatureKey())) {
            jwt.setSignatureKey(existing.getSignatureKey());
        }
    }

    private void preserveOAuthKeys(AppsOAuth20Details oauth,
                                   ApplicationDetailsDto request, Apps application) {
        AppsOAuth20Details existing;
        try {
            existing = oauthDetails(request.id(), application);
        } catch (NotFoundException exception) {
            return;
        }
        if (!isSecretSupplied(request.algorithmKey())) {
            oauth.setAlgorithmKey(existing.getAlgorithmKey());
        }
        if (!isSecretSupplied(request.signatureKey())) {
            oauth.setSignatureKey(existing.getSignatureKey());
        }
    }

    private String maskSecret(String value) {
        return StringUtils.isBlank(value) ? value : MASK;
    }

    private boolean isSecretSupplied(String value) {
        return StringUtils.isNotBlank(value) && !MASK.equals(value);
    }

    private Apps requireApplication(String id, UserInfo currentUser) {
        Apps application = appsService.get(id);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "Application not found: " + id);
        }
        return application;
    }

    private <T extends Apps> T requireDetails(T details, String id) {
        if (details == null) {
            throw new NotFoundException("APPLICATION_DETAILS_NOT_FOUND",
                    "Application details not found: " + id);
        }
        return details;
    }

    private ApplicationDetailsDto toView(Apps details) {
        return dtoMapper.view(details, ApplicationDetailsDto.class);
    }

    private String protocolValue(ApplicationProtocol protocol) {
        return switch (protocol) {
            case CAS -> ConstsProtocols.CAS;
            case EXTENDED_API -> ConstsProtocols.EXTENDED_API;
            case FORM_BASED -> ConstsProtocols.FORMBASED;
            case JWT -> ConstsProtocols.JWT;
            case OAUTH20 -> ConstsProtocols.OAUTH20;
            case TOKEN_BASED -> ConstsProtocols.TOKENBASED;
        };
    }
}
