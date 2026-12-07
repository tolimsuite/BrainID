package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.metadata.entity.Saml20Metadata;
import cn.tolim.brainid.communal.protocol.saml20.provider.LogoutSamlEndpoint;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.Validate;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.core.NameIDType;
import org.opensaml.saml.saml2.metadata.ContactPersonTypeEnumeration;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.CredentialResolver;
import org.opensaml.security.credential.UsageType;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.security.criteria.UsageCriterion;
import net.shibboleth.shared.xml.SerializeSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

@Tag(name = "SAML 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
@RequestMapping(value = {ApiVersion.PREFIX + "/metadata/saml20"})
public class SamlMetadataEndpoint {
    private static final Logger logger = LoggerFactory
            .getLogger(SamlMetadataEndpoint.class);

    private final KeyStoreLoader keyStoreLoader;
    private final String issuerEntityName;
    private final Saml20Metadata saml20Metadata;
    private final ApplicationConfig applicationConfig;

    private Credential signingCredential;

    public SamlMetadataEndpoint(
            @Qualifier("keyStoreLoader") KeyStoreLoader keyStoreLoader,
            @Qualifier("issuerEntityName") String issuerEntityName,
            @Qualifier("saml20Metadata") Saml20Metadata saml20Metadata,
            ApplicationConfig applicationConfig) {
        this.keyStoreLoader = keyStoreLoader;
        this.issuerEntityName = issuerEntityName;
        this.saml20Metadata = saml20Metadata;
        this.applicationConfig = applicationConfig;
    }

    @Operation(summary = "SAML 2.0 元数据接口", description = "参数brainid_metadata_APPID", method = "GET")
    @RequestMapping(value = "/" + WebConstants.BRAINID_METADATA_PREFIX + "{appid}.xml", produces = "application/xml", method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public String metadata(HttpServletRequest request,
                           HttpServletResponse response, @PathVariable("appid") String appId) {
        response.setContentType(ContentType.APPLICATION_XML_UTF8);
        if (signingCredential == null) {
            TrustResolver trustResolver = new TrustResolver();
            CredentialResolver credentialResolver = trustResolver.buildKeyStoreCredentialResolver(
                    keyStoreLoader,
                    keyStoreLoader.getAlias(),
                    keyStoreLoader.getKeystorePassword());

            CriteriaSet criteriaSet = new CriteriaSet();

            criteriaSet.add(new EntityIdCriterion(keyStoreLoader.getAlias()));

            criteriaSet.add(new UsageCriterion(UsageType.SIGNING));

            try {
                signingCredential = credentialResolver.resolveSingle(criteriaSet);
            } catch (ResolverException e) {
                logger.error("Credential Resolver error .", e);

            }
        }

        Validate.notNull(signingCredential);

        try {

            MetadataGenerator metadataGenerator = new MetadataGenerator();

            IDPSSODescriptor descriptor = metadataGenerator.buildIDPSSODescriptor();
            String authzUri = applicationConfig.getAuthzUri();

            descriptor.getSingleSignOnServices().add(
                    metadataGenerator.getSingleSignOnService(authzUri + ApiVersion.PREFIX + "/authz/saml20/" + appId, null));

            descriptor.getSingleSignOnServices().add(
                    metadataGenerator.getSingleSignOnService(authzUri + ApiVersion.PREFIX + "/authz/saml20/" + appId, SAMLConstants.SAML2_REDIRECT_BINDING_URI));

            descriptor.getSingleSignOnServices().add(
                    metadataGenerator.getSingleSignOnService(authzUri + ApiVersion.PREFIX + "/authz/saml20/" + appId, SAMLConstants.SAML2_POST_SIMPLE_SIGN_BINDING_URI));

            descriptor.getSingleLogoutServices().add(
                    metadataGenerator.getSingleLogoutService(
                            authzUri + LogoutSamlEndpoint.ENDPOINT,
                            SAMLConstants.SAML2_REDIRECT_BINDING_URI));

            descriptor.getManageNameIDServices().add(
                    metadataGenerator.getManageNameIDService(authzUri + ApiVersion.PREFIX + "/metadata/saml20/" + WebConstants.BRAINID_METADATA_PREFIX + appId + ".xml"));

            descriptor.getKeyDescriptors().add(metadataGenerator.generateEncryptionKeyDescriptor(signingCredential));

            descriptor.getKeyDescriptors().add(metadataGenerator.generateSignKeyDescriptor(signingCredential));

            descriptor.getNameIDFormats().add(metadataGenerator.generateNameIDFormat(NameIDType.TRANSIENT));
            descriptor.getNameIDFormats().add(metadataGenerator.generateNameIDFormat(NameIDType.PERSISTENT));
            descriptor.getNameIDFormats().add(metadataGenerator.generateNameIDFormat(NameIDType.EMAIL));
            descriptor.getNameIDFormats().add(metadataGenerator.generateNameIDFormat(NameIDType.ENTITY));

            ContactPersonTypeEnumeration contactPersonType = null;
            if (saml20Metadata.getContactType().equalsIgnoreCase(Saml20Metadata.ContactPersonType.ADMINISTRATIVE)) {
                contactPersonType = ContactPersonTypeEnumeration.ADMINISTRATIVE;
            } else if (saml20Metadata.getContactType().equalsIgnoreCase(Saml20Metadata.ContactPersonType.TECHNICAL)) {
                contactPersonType = ContactPersonTypeEnumeration.TECHNICAL;
            } else if (saml20Metadata.getContactType().equalsIgnoreCase(Saml20Metadata.ContactPersonType.BILLING)) {
                contactPersonType = ContactPersonTypeEnumeration.BILLING;
            } else if (saml20Metadata.getContactType().equalsIgnoreCase(Saml20Metadata.ContactPersonType.SUPPORT)) {
                contactPersonType = ContactPersonTypeEnumeration.SUPPORT;
            } else if (saml20Metadata.getContactType().equalsIgnoreCase(Saml20Metadata.ContactPersonType.OTHER)) {
                contactPersonType = ContactPersonTypeEnumeration.OTHER;
            }
            descriptor.getContactPersons().add(metadataGenerator.getContactPerson(
                    saml20Metadata.getCompany(),
                    saml20Metadata.getGivenName(),
                    saml20Metadata.getSurName(),
                    saml20Metadata.getEmailAddress(),
                    saml20Metadata.getTelephoneNumber(),
                    contactPersonType));

            descriptor.setOrganization(metadataGenerator.getOrganization(
                    saml20Metadata.getOrgName(),
                    saml20Metadata.getOrgDisplayName(),
                    saml20Metadata.getOrgURL()));

            EntityDescriptor entityDescriptor = metadataGenerator.buildEntityDescriptor(issuerEntityName, descriptor);

            String entityDescriptorXml = SerializeSupport.prettyPrintXML(metadataGenerator.marshallerMetadata(entityDescriptor));

            logger.trace("EntityDescriptor element XML : \\n");
            logger.trace(entityDescriptorXml);

            return entityDescriptorXml;
        } catch (Exception e) {
            logger.error(e.getMessage(), e);
        }

        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<root>" + WebContext.version() + "</root>";
    }

}
