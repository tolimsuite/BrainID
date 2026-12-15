package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.Duration;
import java.time.Instant;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public final class SamlRequestValidator {

  private static final Duration MAX_PAST = Duration.ofMinutes(5);
  private static final Duration MAX_FUTURE = Duration.ofMinutes(1);

  private final SamlReplayCache replayCache;

  public SamlRequestValidator(SamlReplayCache replayCache) {
    Assert.notNull(replayCache, "replayCache must not be null");
    this.replayCache = replayCache;
  }

  public void validate(SamlAuthnRequest request, SamlProtocolConfig config) {
    if (!StringUtils.hasText(request.getId())
        || !StringUtils.hasText(request.getIssuer())
        || request.getIssueInstant() == null) {
      throw new SamlAuthenticationException(
          "INVALID_REQUEST", Messages.get("error.protocol.saml.invalid_request"));
    }
    Instant now = Instant.now();
    if (request.getIssueInstant().isBefore(now.minus(MAX_PAST))
        || request.getIssueInstant().isAfter(now.plus(MAX_FUTURE))) {
      throw new SamlAuthenticationException(
          "REQUEST_EXPIRED", Messages.get("error.protocol.saml.request_expired"));
    }
    if (!request.getIssuer().equals(config.getSpEntityId())) {
      throw new SamlAuthenticationException(
          "INVALID_ISSUER", Messages.get("error.protocol.saml.invalid_issuer"));
    }
    String expectedDestination = SamlEndpointUrls.ssoUrl(config.getAppCode());
    if (StringUtils.hasText(request.getDestination())
        && !expectedDestination.equals(request.getDestination())) {
      throw new SamlAuthenticationException(
          "INVALID_DESTINATION", Messages.get("error.protocol.saml.invalid_destination"));
    }
    if (StringUtils.hasText(request.getAssertionConsumerServiceUrl())
        && !request.getAssertionConsumerServiceUrl().equals(config.getAcsUrl())) {
      throw new SamlAuthenticationException(
          "INVALID_ACS", Messages.get("error.protocol.saml.invalid_acs"));
    }
    if (!replayCache.markProcessed(config.getAppId(), request.getId())) {
      throw new SamlAuthenticationException(
          "REPLAYED_REQUEST", Messages.get("error.protocol.saml.replayed_request"));
    }
  }
}
