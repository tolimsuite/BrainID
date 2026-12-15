package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.CertUtils;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml.saml2.metadata.SingleLogoutService;
import org.opensaml.saml.saml2.metadata.SingleSignOnService;
import org.opensaml.security.credential.UsageType;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import se.swedenconnect.opensaml.saml2.metadata.build.EntityDescriptorBuilder;
import se.swedenconnect.opensaml.saml2.metadata.build.IDPSSODescriptorBuilder;
import se.swedenconnect.opensaml.saml2.metadata.build.KeyDescriptorBuilder;
import se.swedenconnect.opensaml.saml2.metadata.build.SingleLogoutServiceBuilder;
import se.swedenconnect.opensaml.saml2.metadata.build.SingleSignOnServiceBuilder;

public final class SamlMetadataGenerator {

  public String generate(SamlProtocolConfig config) {
    OpenSamlRuntime.ensureInitialized();
    Assert.notNull(config, "config must not be null");
    if (!StringUtils.hasText(config.getSigningCertificate())) {
      throw new IllegalStateException(
          Messages.get("error.protocol.saml.signing_certificate_missing"));
    }
    String entityId = SamlEndpointUrls.entityId(config.getAppCode());
    String ssoUrl = SamlEndpointUrls.ssoUrl(config.getAppCode());
    String sloUrl = SamlEndpointUrls.sloUrl(config.getAppCode());
    X509Certificate certificate = CertUtils.loadCertFromString(config.getSigningCertificate());
    KeyDescriptor keyDescriptor =
        KeyDescriptorBuilder.builder()
            .use(UsageType.SIGNING)
            .certificate(certificate)
            .build();
    SingleSignOnService redirect =
        SingleSignOnServiceBuilder.builder().redirectBinding().location(ssoUrl).build();
    SingleSignOnService post =
        SingleSignOnServiceBuilder.builder().postBinding().location(ssoUrl).build();
    SingleLogoutService sloRedirect =
        SingleLogoutServiceBuilder.builder().redirectBinding().location(sloUrl).build();
    SingleLogoutService sloPost =
        SingleLogoutServiceBuilder.builder().postBinding().location(sloUrl).build();
    String[] nameIdFormats =
        Arrays.stream(SamlNameIdFormat.values()).map(SamlNameIdFormat::getUri).toArray(String[]::new);
    IDPSSODescriptor descriptor =
        IDPSSODescriptorBuilder.builder()
            .wantAuthnRequestsSigned(Boolean.TRUE.equals(config.getRequireSignedRequests()))
            .keyDescriptors(keyDescriptor)
            .nameIDFormats(nameIdFormats)
            .singleSignOnServices(redirect, post)
            .singleLogoutServices(sloRedirect, sloPost)
            .build();
    EntityDescriptor metadata =
        EntityDescriptorBuilder.builder().entityID(entityId).roleDescriptors(descriptor).build();
    try {
      return SerializeSupport.nodeToString(XMLObjectSupport.marshall(metadata));
    } catch (Exception e) {
      throw new IllegalStateException(
          Messages.get("error.protocol.saml.metadata_generation_failed"), e);
    }
  }
}
