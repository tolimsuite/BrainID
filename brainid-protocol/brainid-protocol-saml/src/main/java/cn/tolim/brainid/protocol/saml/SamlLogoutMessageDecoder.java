package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.Instant;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.opensaml.saml.saml2.core.NameID;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public final class SamlLogoutMessageDecoder {

  private static final Duration MAX_PAST = Duration.ofMinutes(5);
  private static final Duration MAX_FUTURE = Duration.ofMinutes(1);

  private final SamlMessageDecoder messageDecoder = new SamlMessageDecoder();
  private final SamlSignatureValidator signatureValidator = new SamlSignatureValidator();
  private final SamlReplayCache replayCache;

  public SamlLogoutMessageDecoder(SamlReplayCache replayCache) {
    Assert.notNull(replayCache, "replayCache must not be null");
    this.replayCache = replayCache;
  }

  public SamlLogoutRequest decodeLogoutRequest(
      HttpServletRequest request, SamlProtocolConfig config) {
    DecodedSamlMessage decoded = this.messageDecoder.decode(request);
    if (!(decoded.message() instanceof LogoutRequest logoutRequest)) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    validateRequestBasics(
        logoutRequest.getID(),
        issuer(logoutRequest.getIssuer()),
        logoutRequest.getIssueInstant(),
        logoutRequest.getDestination(),
        SamlEndpointUrls.sloUrl(config.getAppCode()),
        config);
    this.signatureValidator.validate(request, logoutRequest, config, true);
    if (!this.replayCache.markProcessed(config.getAppId(), "logout:" + logoutRequest.getID())) {
      throw new SamlAuthenticationException(
          "REPLAYED_REQUEST", Messages.get("error.protocol.saml.replayed_request"));
    }
    NameID nameId = logoutRequest.getNameID();
    return new SamlLogoutRequest(
        logoutRequest.getID(),
        issuer(logoutRequest.getIssuer()),
        nameId == null ? null : nameId.getValue(),
        decoded.relayState(),
        logoutRequest.getIssueInstant());
  }

  public SamlLogoutResponse decodeLogoutResponse(
      HttpServletRequest request, SamlProtocolConfig config) {
    DecodedSamlMessage decoded = this.messageDecoder.decode(request);
    if (!(decoded.message() instanceof LogoutResponse logoutResponse)) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    validateRequestBasics(
        logoutResponse.getID(),
        issuer(logoutResponse.getIssuer()),
        logoutResponse.getIssueInstant(),
        logoutResponse.getDestination(),
        config.getSloUrl(),
        config);
    this.signatureValidator.validate(request, logoutResponse, config, false);
    return new SamlLogoutResponse(
        logoutResponse.getID(),
        issuer(logoutResponse.getIssuer()),
        decoded.relayState(),
        logoutResponse.getIssueInstant());
  }

  private void validateRequestBasics(
      String id,
      String issuer,
      Instant issueInstant,
      String destination,
      String expectedDestination,
      SamlProtocolConfig config) {
    if (!StringUtils.hasText(id)
        || !StringUtils.hasText(issuer)
        || issueInstant == null
        || !issuer.equals(config.getSpEntityId())) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    Instant now = Instant.now();
    if (issueInstant.isBefore(now.minus(MAX_PAST)) || issueInstant.isAfter(now.plus(MAX_FUTURE))) {
      throw new SamlAuthenticationException(
          "REQUEST_EXPIRED", Messages.get("error.protocol.saml.request_expired"));
    }
    if (StringUtils.hasText(destination)
        && StringUtils.hasText(expectedDestination)
        && !expectedDestination.equals(destination)) {
      throw new SamlAuthenticationException(
          "INVALID_DESTINATION", Messages.get("error.protocol.saml.invalid_destination"));
    }
  }

  private String issuer(org.opensaml.saml.saml2.core.Issuer issuer) {
    return issuer == null ? null : issuer.getValue();
  }
}
