package cn.tolim.brainid.communal.protocol.saml20.metadata;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import org.junit.jupiter.api.Test;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;
import org.opensaml.saml.saml2.core.NameIDType;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.CredentialResolver;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.criteria.UsageCriterion;
import org.opensaml.storage.impl.MemoryStorageService;
import org.opensaml.storage.impl.StorageServiceReplayCache;
import org.springframework.core.io.ClassPathResource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MetadataGeneratorTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    void buildsMetadataFromRealTestKeyStore() throws Exception {
        SamlBootstrap.initialize();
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
                issueInstantHandler(),
                replayHandler(),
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
            throws ResolverException {
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(ALIAS));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));
        return credentialResolver.resolveSingle(criteriaSet);
    }

    private static MessageLifetimeSecurityHandler issueInstantHandler()
            throws Exception {
        MessageLifetimeSecurityHandler handler = new MessageLifetimeSecurityHandler();
        handler.setClockSkew(Duration.ofSeconds(90));
        handler.setMessageLifetime(Duration.ofSeconds(300));
        handler.setRequiredRule(true);
        handler.initialize();
        return handler;
    }

    private static MessageReplaySecurityHandler replayHandler() throws Exception {
        MemoryStorageService storageService = new MemoryStorageService();
        storageService.setId("test.replay.storage");
        storageService.initialize();
        StorageServiceReplayCache replayCache = new StorageServiceReplayCache();
        replayCache.setId("test.replay.cache");
        replayCache.setStorage(storageService);
        replayCache.initialize();
        MessageReplaySecurityHandler handler = new MessageReplaySecurityHandler();
        handler.setReplayCache(replayCache);
        handler.setExpires(Duration.ofHours(4));
        handler.initialize();
        return handler;
    }
}