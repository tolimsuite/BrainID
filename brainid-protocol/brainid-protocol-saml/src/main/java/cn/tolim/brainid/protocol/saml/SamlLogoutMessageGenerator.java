package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Instant;
import java.util.UUID;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public final class SamlLogoutMessageGenerator {

  public String generateLogoutRequest(SamlProtocolConfig config, UserDetails user) {
    OpenSamlRuntime.ensureInitialized();
    Assert.notNull(config, "config must not be null");
    Assert.notNull(user, "user must not be null");
    String destination = requireSloUrl(config);
    Instant now = Instant.now();
    LogoutRequest request = build(LogoutRequest.DEFAULT_ELEMENT_NAME);
    request.setID("_" + UUID.randomUUID());
    request.setVersion(SAMLVersion.VERSION_20);
    request.setIssueInstant(now);
    request.setDestination(destination);
    request.setIssuer(issuer(SamlEndpointUrls.entityId(config.getAppCode())));
    SamlNameIdFormat format =
        config.getNameIdFormat() == null ? SamlNameIdFormat.UNSPECIFIED : config.getNameIdFormat();
    SamlNameIdValueType valueType =
        config.getNameIdValueType() == null
            ? SamlNameIdValueType.USERNAME
            : config.getNameIdValueType();
    String value = nameIdValue(valueType, user);
    NameID nameId = build(NameID.DEFAULT_ELEMENT_NAME);
    nameId.setValue(value);
    nameId.setFormat(format.getUri());
    request.setNameID(nameId);
    return serialize(request);
  }

  public String generateLogoutResponse(SamlProtocolConfig config, String inResponseTo) {
    OpenSamlRuntime.ensureInitialized();
    Assert.notNull(config, "config must not be null");
    String destination = requireSloUrl(config);
    Instant now = Instant.now();
    LogoutResponse response = build(LogoutResponse.DEFAULT_ELEMENT_NAME);
    response.setID("_" + UUID.randomUUID());
    response.setVersion(SAMLVersion.VERSION_20);
    response.setIssueInstant(now);
    response.setDestination(destination);
    response.setInResponseTo(inResponseTo);
    response.setIssuer(issuer(SamlEndpointUrls.entityId(config.getAppCode())));
    Status status = build(Status.DEFAULT_ELEMENT_NAME);
    StatusCode statusCode = build(StatusCode.DEFAULT_ELEMENT_NAME);
    statusCode.setValue(StatusCode.SUCCESS);
    status.setStatusCode(statusCode);
    response.setStatus(status);
    return serialize(response);
  }

  private String requireSloUrl(SamlProtocolConfig config) {
    if (!StringUtils.hasText(config.getSloUrl())) {
      throw new SamlAuthenticationException(
          "SLO_NOT_CONFIGURED", Messages.get("error.protocol.saml.slo_not_configured"));
    }
    return config.getSloUrl();
  }

  private Issuer issuer(String entityId) {
    Issuer issuer = build(Issuer.DEFAULT_ELEMENT_NAME);
    issuer.setValue(entityId);
    return issuer;
  }

  private String nameIdValue(SamlNameIdValueType valueType, UserDetails user) {
    String value =
        switch (valueType) {
          case USERNAME -> user.getUsername();
          case EMAIL -> user.getEmail();
          case USER_ID -> user.getId();
        };
    if (!StringUtils.hasText(value)) {
      throw new SamlAuthenticationException(
          "NAME_ID_VALUE_MISSING", Messages.get("error.protocol.saml.name_id_missing"));
    }
    return value;
  }

  private String serialize(org.opensaml.core.xml.XMLObject object) {
    try {
      return SerializeSupport.nodeToString(XMLObjectSupport.marshall(object));
    } catch (Exception e) {
      throw new SamlAuthenticationException(
          "LOGOUT_GENERATION_FAILED",
          Messages.get("error.protocol.saml.logout_generation_failed"),
          e);
    }
  }

  @SuppressWarnings("unchecked")
  private <T> T build(javax.xml.namespace.QName name) {
    return (T) XMLObjectSupport.buildXMLObject(name);
  }
}
