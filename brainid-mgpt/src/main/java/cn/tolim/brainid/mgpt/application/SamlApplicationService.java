package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.constant.auth.ConstsEntryType;
import cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.metadata.MetadataDescriptorUtil;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.common.xml.SAMLConstants;
import org.opensaml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml2.metadata.SPSSODescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.security.cert.X509Certificate;
import java.util.List;

@Service
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class SamlApplicationService {

    private static final String MASK = "********";

    private final AppsService appsService;
    private final AppsSaml20DetailsService detailsService;
    private final FileUploadService fileUploadService;
    private final PasswordReciprocal passwordReciprocal;
    private final KeyStoreLoader keyStoreLoader;
    private final AdminDtoMapper dtoMapper;
    private final ApplicationSecretGenerator secretGenerator;
    private final AuthorizationVersionService versionService;
    private final HistorySystemLogsService systemLogsService;

    public SamlApplicationService(AppsService appsService,
                                  AppsSaml20DetailsService detailsService,
                                  FileUploadService fileUploadService,
                                  PasswordReciprocal passwordReciprocal,
                                  KeyStoreLoader keyStoreLoader,
                                  AdminDtoMapper dtoMapper,
                                  ApplicationSecretGenerator secretGenerator,
                                  AuthorizationVersionService versionService,
                                  HistorySystemLogsService systemLogsService) {
        this.appsService = appsService;
        this.detailsService = detailsService;
        this.fileUploadService = fileUploadService;
        this.passwordReciprocal = passwordReciprocal;
        this.keyStoreLoader = keyStoreLoader;
        this.dtoMapper = dtoMapper;
        this.secretGenerator = secretGenerator;
        this.versionService = versionService;
        this.systemLogsService = systemLogsService;
    }

    public ApplicationDetailsDto initialize() {
        AppsSAML20Details details = new AppsSAML20Details();
        details.setId(details.generateId());
        details.setProtocol(ConstsProtocols.SAML20);
        details.setSecret(secretGenerator.random(24));
        return toView(details);
    }

    public ApplicationDetailsDto get(String id, UserInfo currentUser) {
        requireApplication(id, currentUser);
        AppsSAML20Details details = detailsService.get(id, false);
        if (details == null) {
            throw new NotFoundException("APPLICATION_DETAILS_NOT_FOUND",
                    "SAML application details not found: " + id);
        }
        details.setSecret(maskSecret(details.getSecret()));
        details.setSharedPassword(maskSecret(details.getSharedPassword()));
        details.transIconBase64();
        return toView(details);
    }

    @Transactional
    public void create(ApplicationDetailsDto request, UserInfo currentUser) {
        AppsSAML20Details details = dtoMapper.entity(request, AppsSAML20Details.class);
        if (request.status() == null) {
            details.setStatus(1);
        }
        details.setAccessMode(AccessMode.RESTRICTED.name());
        details.setDataDefault(DataDefault.NONE.name());
        transform(details, true, true, currentUser);
        details.setInstId(currentUser.getInstId());
        if (detailsService.insert(details) && appsService.insertApp(details)) {
            versionService.bumpAll(currentUser.getInstId(), details.getId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, details,
                    ConstsAct.CREATE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("SAML application could not be created");
    }

    @Transactional
    public void update(ApplicationDetailsDto request, UserInfo currentUser) {
        Apps existing = requireApplication(request.id(), currentUser);
        AppsSAML20Details details = dtoMapper.entity(request, AppsSAML20Details.class);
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
        details.setInstId(currentUser.getInstId());
        if (detailsService.update(details) && appsService.updateApp(details)) {
            appsService.invalidate(details.getId());
            versionService.bumpTenant(currentUser.getInstId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, details,
                    ConstsAct.UPDATE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("SAML application could not be updated");
    }

    @Transactional
    public void delete(List<String> ids, UserInfo currentUser) {
        for (String id : ids) {
            requireApplication(id, currentUser);
        }
        if (detailsService.deleteBatch(ids) && appsService.deleteBatch(ids)) {
            ids.forEach(appsService::invalidate);
            versionService.bumpTenant(currentUser.getInstId());
            systemLogsService.insert(ConstsEntryType.APPLICATION, ids,
                    ConstsAct.DELETE, ConstsActResult.SUCCESS, currentUser);
            return;
        }
        throw new IllegalStateException("SAML application could not be deleted");
    }

    private void transform(AppsSAML20Details details, boolean encodeSharedPassword,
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
        if (StringUtils.isNotBlank(details.getMetaFileId())) {
            FileUpload upload = fileUploadService.get(
                    details.getMetaFileId(), currentUser.getInstId());
            if (upload == null
                    || !currentUser.getUsername().equals(upload.getCreatedBy())) {
                throw new NotFoundException("UPLOAD_NOT_FOUND",
                        "SAML metadata upload not found: " + details.getMetaFileId());
            }
            resolveUploadedFile(details, upload.getUploaded());
            fileUploadService.delete(details.getMetaFileId(), currentUser.getInstId());
        }
        if (details.getTrustCert() != null) {
            X509Certificate certificate = details.getTrustCert();
            details.setCertSubject(X509CertUtils.getSubjectName(certificate));
            details.setCertExpiration(X509CertUtils.getNotAfter(certificate));
            details.setCertIssuer(X509CertUtils.getIssuerCommonName(certificate));
            details.setKeyStore(keyStoreLoader.encodeWithTrustCertificate(
                    certificate, details.getEntityId()));
        }
    }

    private void resolveUploadedFile(AppsSAML20Details details, byte[] payload) {
        if (StringUtils.isBlank(details.getFileType())) {
            return;
        }
        if ("certificate".equals(details.getFileType())) {
            try {
                X509Certificate certificate =
                        X509CertUtils.loadCertFromInputStream(new ByteArrayInputStream(payload));
                details.setTrustCert(certificate);
            } catch (Exception exception) {
                throw new ValidationException("SAML_CERTIFICATE_INVALID",
                        "SAML trust certificate could not be parsed", exception);
            }
            return;
        }
        if ("metadata_file".equals(details.getFileType())) {
            resolveMetadata(details, new ByteArrayInputStream(payload));
        }
    }

    private void resolveMetadata(AppsSAML20Details details, ByteArrayInputStream input) {
        try {
            EntityDescriptor entityDescriptor =
                    MetadataDescriptorUtil.getInstance().getEntityDescriptor(input);
            SPSSODescriptor descriptor =
                    entityDescriptor.getSPSSODescriptor(SAMLConstants.SAML20P_NS);
            String encodedCertificate = descriptor.getKeyDescriptors().get(0)
                    .getKeyInfo().getX509Datas().get(0)
                    .getX509Certificates().get(0).getValue();
            details.setTrustCert(X509CertUtils.loadCertFromB64Encoded(encodedCertificate));
            details.setSpAcsUrl(descriptor.getAssertionConsumerServices().get(0).getLocation());
            details.setEntityId(entityDescriptor.getEntityID());
            if (StringUtils.isBlank(details.getIssuer())) {
                details.setIssuer(entityDescriptor.getEntityID());
            }
            if (StringUtils.isBlank(details.getAudience())) {
                details.setAudience(entityDescriptor.getEntityID());
            }
        } catch (Exception exception) {
            throw new ValidationException("SAML_METADATA_INVALID",
                    "SAML metadata could not be parsed", exception);
        }
    }

    private ApplicationDetailsDto toView(AppsSAML20Details details) {
        return dtoMapper.view(details, ApplicationDetailsDto.class);
    }

    private Apps requireApplication(String id, UserInfo currentUser) {
        Apps application = appsService.get(id);
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application not found: " + id);
        }
        return application;
    }

    private String maskSecret(String value) {
        return StringUtils.isBlank(value) ? value : MASK;
    }

    private boolean isSecretSupplied(String value) {
        return StringUtils.isNotBlank(value) && !MASK.equals(value);
    }
}
