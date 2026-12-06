package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import org.junit.jupiter.api.Test;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;
import org.opensaml.saml2.core.NameIDType;
import org.opensaml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.util.storage.MapBasedStorageService;
import org.opensaml.util.storage.ReplayCache;
import org.opensaml.xml.security.CriteriaSet;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.Credential;
import org.opensaml.xml.security.credential.CredentialResolver;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.security.criteria.EntityIDCriteria;
import org.opensaml.xml.security.criteria.UsageCriteria;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class MetadataGeneratorTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    void buildsMetadataFromRealTestKeyStore() throws Exception {
        org.opensaml.DefaultBootstrap.bootstrap();
        KeyStoreLoader keyStoreLoader = new KeyStoreLoader();
        keyStoreLoader.setKeystoreFile(new ClassPathResource("keystore/test-idp.jks"));
        keyStoreLoader.setKeystorePassword(PASSWORD);
        keyStoreLoader.setKeystoreType("JKS");
        keyStoreLoader.setAlias(ALIAS);
        keyStoreLoader.setEntityName("https://idp.example.test");
        keyStoreLoader.afterPropertiesSet();

        TrustResolver trustResolver = new TrustResolver(
                keyStoreLoader,
                ALIAS,
                PASSWORD,
                new IssueInstantRule(90, 300),
                new MessageReplayRule(new ReplayCache(new MapBasedStorageService<>(), 14400000)),
                "POST");

        Credential signingCredential = resolveSigningCredential(
                trustResolver.getKeyStoreCredentialResolver());
        assertThat(signingCredential).isNotNull();

        MetadataGenerator metadataGenerator = new MetadataGenerator();
        IDPSSODescriptor descriptor = metadataGenerator.buildIDPSSODescriptor();
        descriptor.getSingleSignOnServices().add(
                metadataGenerator.getSingleSignOnService("https://oauth.example.test/saml", null));
        descriptor.getKeyDescriptors().add(
                metadataGenerator.generateSignKeyDescriptor(signingCredential));
        descriptor.getNameIDFormats().add(
                metadataGenerator.generateNameIDFormat(NameIDType.PERSISTENT));
        descriptor.setOrganization(
                metadataGenerator.getOrganization("BrainID Test", "BrainID Test", "https://example.test"));

        EntityDescriptor entityDescriptor = metadataGenerator.buildEntityDescriptor(
                "https://idp.example.test", descriptor);

        assertThat(entityDescriptor.getEntityID()).isEqualTo("https://idp.example.test");
        assertThat(entityDescriptor.getIDPSSODescriptor("urn:oasis:names:tc:SAML:2.0:protocol"))
                .isNotNull();
    }

    private Credential resolveSigningCredential(CredentialResolver credentialResolver)
            throws SecurityException {
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIDCriteria(ALIAS));
        criteriaSet.add(new UsageCriteria(UsageType.SIGNING));
        return credentialResolver.resolveSingle(criteriaSet);
    }
}
