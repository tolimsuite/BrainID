package cn.tolim.brainid.protocol.saml;

import static cn.tolim.brainid.protocol.saml.constant.SamlProtocolConstants.BEARER_CONFIRMATION;
import static cn.tolim.brainid.protocol.saml.constant.SamlProtocolConstants.NO_AUTHN_CONTEXT;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.CertUtils;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.shibboleth.shared.xml.SerializeSupport;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.AttributeStatement;
import org.opensaml.saml.saml2.core.Audience;
import org.opensaml.saml.saml2.core.AudienceRestriction;
import org.opensaml.saml.saml2.core.AuthnContext;
import org.opensaml.saml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml.saml2.core.AuthnStatement;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.EncryptedAssertion;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.saml.saml2.core.Subject;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.opensaml.saml.saml2.core.SubjectConfirmationData;
import org.opensaml.saml.saml2.encryption.Encrypter;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.xmlsec.SignatureSigningParameters;
import org.opensaml.xmlsec.encryption.support.DataEncryptionParameters;
import org.opensaml.xmlsec.encryption.support.EncryptionConstants;
import org.opensaml.xmlsec.encryption.support.KeyEncryptionParameters;
import org.opensaml.xmlsec.keyinfo.impl.X509KeyInfoGeneratorFactory;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.SignatureSupport;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import se.swedenconnect.opensaml.saml2.attribute.AttributeBuilder;

public final class SamlResponseGenerator {

  public SamlResponse generate(
      SamlProtocolConfig config,
      UserDetails user,
      SamlAuthnRequest authnRequest,
      String sessionId) {
    OpenSamlRuntime.ensureInitialized();
    Assert.notNull(config, "config must not be null");
    Assert.notNull(user, "user must not be null");
    Assert.notNull(authnRequest, "authnRequest must not be null");
    SamlAuthenticationException invalid =
        new SamlAuthenticationException(
            "INVALID_CONFIG", Messages.get("error.protocol.saml.invalid_config"));
    if (!StringUtils.hasText(config.getAcsUrl())
        || !StringUtils.hasText(config.getSigningCertificate())
        || !StringUtils.hasText(config.getSigningPrivateKey())) {
      throw invalid;
    }
    Duration timeToLive = config.getAssertionTimeToLive();
    if (timeToLive == null || timeToLive.isZero() || timeToLive.isNegative()) {
      throw invalid;
    }
    SamlNameIdFormat nameIdFormat =
        config.getNameIdFormat() == null ? SamlNameIdFormat.UNSPECIFIED : config.getNameIdFormat();
    SamlNameIdValueType valueType =
        config.getNameIdValueType() == null
            ? SamlNameIdValueType.USERNAME
            : config.getNameIdValueType();
    String nameIdValue = nameIdValue(valueType, user);
    Instant now = Instant.now();
    Instant expiresAt = now.plus(timeToLive);
    String idpEntityId = SamlEndpointUrls.entityId(config.getAppCode());

    X509Certificate certificate = CertUtils.loadCertFromString(config.getSigningCertificate());
    PrivateKey privateKey = CertUtils.readPrivateKey(config.getSigningPrivateKey(), "");
    BasicX509Credential credential = new BasicX509Credential(certificate, privateKey);

    Response response = buildObject(Response.DEFAULT_ELEMENT_NAME);
    response.setID("_" + UUID.randomUUID());
    response.setIssueInstant(now);
    response.setVersion(SAMLVersion.VERSION_20);
    response.setDestination(config.getAcsUrl());
    if (StringUtils.hasText(authnRequest.getId())) {
      response.setInResponseTo(authnRequest.getId());
    }
    response.setIssuer(issuer(idpEntityId));

    Status status = buildObject(Status.DEFAULT_ELEMENT_NAME);
    StatusCode statusCode = buildObject(StatusCode.DEFAULT_ELEMENT_NAME);
    statusCode.setValue(StatusCode.SUCCESS);
    status.setStatusCode(statusCode);
    response.setStatus(status);

    Assertion assertion = buildObject(Assertion.DEFAULT_ELEMENT_NAME);
    assertion.setID("_" + UUID.randomUUID());
    assertion.setIssueInstant(now);
    assertion.setVersion(SAMLVersion.VERSION_20);
    assertion.setIssuer(issuer(idpEntityId));

    Subject subject = buildObject(Subject.DEFAULT_ELEMENT_NAME);
    NameID nameId = buildObject(NameID.DEFAULT_ELEMENT_NAME);
    nameId.setValue(nameIdValue);
    nameId.setFormat(nameIdFormat.getUri());
    subject.setNameID(nameId);
    SubjectConfirmation confirmation = buildObject(SubjectConfirmation.DEFAULT_ELEMENT_NAME);
    confirmation.setMethod(BEARER_CONFIRMATION);
    SubjectConfirmationData confirmationData =
        buildObject(SubjectConfirmationData.DEFAULT_ELEMENT_NAME);
    confirmationData.setRecipient(config.getAcsUrl());
    if (StringUtils.hasText(authnRequest.getId())) {
      confirmationData.setInResponseTo(authnRequest.getId());
    }
    confirmationData.setNotOnOrAfter(expiresAt);
    confirmation.setSubjectConfirmationData(confirmationData);
    subject.getSubjectConfirmations().add(confirmation);
    assertion.setSubject(subject);

    Conditions conditions = buildObject(Conditions.DEFAULT_ELEMENT_NAME);
    conditions.setNotBefore(now.minusSeconds(30));
    conditions.setNotOnOrAfter(expiresAt);
    AudienceRestriction audienceRestriction = buildObject(AudienceRestriction.DEFAULT_ELEMENT_NAME);
    Audience audience = buildObject(Audience.DEFAULT_ELEMENT_NAME);
    audience.setURI(config.getSpEntityId());
    audienceRestriction.getAudiences().add(audience);
    conditions.getAudienceRestrictions().add(audienceRestriction);
    assertion.setConditions(conditions);

    AuthnStatement authnStatement = buildObject(AuthnStatement.DEFAULT_ELEMENT_NAME);
    authnStatement.setAuthnInstant(now);
    authnStatement.setSessionIndex(
        StringUtils.hasText(sessionId) ? sessionId : UUID.randomUUID().toString());
    AuthnContext authnContext = buildObject(AuthnContext.DEFAULT_ELEMENT_NAME);
    AuthnContextClassRef classRef = buildObject(AuthnContextClassRef.DEFAULT_ELEMENT_NAME);
    classRef.setURI(NO_AUTHN_CONTEXT);
    authnContext.setAuthnContextClassRef(classRef);
    authnStatement.setAuthnContext(authnContext);
    assertion.getAuthnStatements().add(authnStatement);

    AttributeStatement attributeStatement = buildObject(AttributeStatement.DEFAULT_ELEMENT_NAME);
    for (Attribute attribute : attributes(user)) {
      attributeStatement.getAttributes().add(attribute);
    }
    assertion.getAttributeStatements().add(attributeStatement);

    try {
      SignatureSigningParameters signingParameters = signingParameters(credential);
      boolean signAssertion = Boolean.TRUE.equals(config.getSignAssertion());
      if (signAssertion) {
        SignatureSupport.signObject(assertion, signingParameters);
      }
      if (Boolean.TRUE.equals(config.getEncryptAssertion())) {
        response.getEncryptedAssertions().add(encryptAssertion(assertion, config));
      } else {
        response.getAssertions().add(assertion);
      }
      if (!signAssertion) {
        SignatureSupport.signObject(response, signingParameters);
      }
      String xml = SerializeSupport.nodeToString(XMLObjectSupport.marshall(response));
      String encoded = Base64.getEncoder().encodeToString(xml.getBytes(StandardCharsets.UTF_8));
      return new SamlResponse(encoded, config.getAcsUrl(), authnRequest.getRelayState());
    } catch (Exception e) {
      throw new SamlAuthenticationException(
          "RESPONSE_GENERATION_FAILED",
          Messages.get("error.protocol.saml.response_generation_failed"),
          e);
    }
  }

  private SignatureSigningParameters signingParameters(BasicX509Credential credential) {
    SignatureSigningParameters parameters = new SignatureSigningParameters();
    parameters.setSigningCredential(credential);
    parameters.setSignatureAlgorithm(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
    parameters.setSignatureReferenceDigestMethod(SignatureConstants.ALGO_ID_DIGEST_SHA256);
    parameters.setSignatureCanonicalizationAlgorithm(
        SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
    parameters.setSignatureReferenceCanonicalizationAlgorithm(
        SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
    X509KeyInfoGeneratorFactory keyInfoFactory = new X509KeyInfoGeneratorFactory();
    keyInfoFactory.setEmitEntityCertificate(true);
    parameters.setKeyInfoGenerator(keyInfoFactory.newInstance());
    return parameters;
  }

  private EncryptedAssertion encryptAssertion(Assertion assertion, SamlProtocolConfig config)
      throws Exception {
    if (!StringUtils.hasText(config.getSpEncryptionCertificate())) {
      throw new SamlAuthenticationException(
          "INVALID_CONFIG", Messages.get("error.protocol.saml.invalid_config"));
    }
    X509Certificate spCertificate =
        CertUtils.loadCertFromString(config.getSpEncryptionCertificate());
    BasicX509Credential spCredential = new BasicX509Credential(spCertificate);
    DataEncryptionParameters dataParameters = new DataEncryptionParameters();
    dataParameters.setAlgorithm(EncryptionConstants.ALGO_ID_BLOCKCIPHER_AES256);
    KeyEncryptionParameters keyParameters = new KeyEncryptionParameters();
    keyParameters.setEncryptionCredential(spCredential);
    keyParameters.setAlgorithm(EncryptionConstants.ALGO_ID_KEYTRANSPORT_RSAOAEP);
    X509KeyInfoGeneratorFactory keyInfoFactory = new X509KeyInfoGeneratorFactory();
    keyInfoFactory.setEmitEntityCertificate(true);
    keyParameters.setKeyInfoGenerator(keyInfoFactory.newInstance());
    Encrypter encrypter = new Encrypter(dataParameters, keyParameters);
    return encrypter.encrypt(assertion);
  }

  private Issuer issuer(String entityId) {
    Issuer issuer = buildObject(Issuer.DEFAULT_ELEMENT_NAME);
    issuer.setValue(entityId);
    return issuer;
  }

  private List<Attribute> attributes(UserDetails user) {
    Map<String, String> values = new LinkedHashMap<>();
    putIfPresent(values, "userId", user.getId());
    putIfPresent(values, "username", user.getUsername());
    putIfPresent(values, "email", user.getEmail());
    putIfPresent(values, "phone", user.getPhone());
    putIfPresent(values, "displayName", user.getFullName());
    putIfPresent(values, "nickName", user.getNickName());
    List<Attribute> attributes = new ArrayList<>();
    for (Map.Entry<String, String> entry : values.entrySet()) {
      attributes.add(
          AttributeBuilder.builder(entry.getKey())
              .nameFormat(Attribute.BASIC)
              .value(entry.getValue())
              .build());
    }
    return attributes;
  }

  private void putIfPresent(Map<String, String> values, String name, String value) {
    if (StringUtils.hasText(value)) {
      values.put(name, value);
    }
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

  @SuppressWarnings("unchecked")
  private <T> T buildObject(javax.xml.namespace.QName name) {
    return (T) XMLObjectSupport.buildXMLObject(name);
  }
}
