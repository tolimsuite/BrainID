package cn.tolim.brainid.protocol.saml;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.protocol.saml.exception.SamlAuthenticationException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SamlRequestValidatorTest {

  private final SamlRequestValidator validator =
      new SamlRequestValidator(new InMemorySamlReplayCache());

  @Test
  void rejectsIssuerMismatch() {
    SamlAuthnRequest request = request("_req1", "https://evil.example.com");

    assertThatThrownBy(() -> validator.validate(request, config()))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("INVALID_ISSUER");
  }

  @Test
  void rejectsReplayedRequest() {
    SamlAuthnRequest request = request("_req1", "https://sp.example.com");
    validator.validate(request, config());

    assertThatThrownBy(() -> validator.validate(request, config()))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("REPLAYED_REQUEST");
  }

  @Test
  void rejectsExpiredRequest() {
    SamlAuthnRequest request = request("_req2", "https://sp.example.com");
    request.setIssueInstant(Instant.now().minus(Duration.ofMinutes(10)));

    assertThatThrownBy(() -> validator.validate(request, config()))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("REQUEST_EXPIRED");
  }

  @Test
  void rejectsAcsMismatch() {
    SamlAuthnRequest request = request("_req3", "https://sp.example.com");
    request.setAssertionConsumerServiceUrl("https://evil.example.com/acs");

    assertThatThrownBy(() -> validator.validate(request, config()))
        .isInstanceOf(SamlAuthenticationException.class)
        .extracting(exception -> ((SamlAuthenticationException) exception).getCode())
        .isEqualTo("INVALID_ACS");
  }

  private SamlAuthnRequest request(String id, String issuer) {
    return SamlAuthnRequest.builder()
        .id(id)
        .issuer(issuer)
        .assertionConsumerServiceUrl("https://sp.example.com/acs")
        .issueInstant(Instant.now())
        .build();
  }

  private SamlProtocolConfig config() {
    return SamlProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("SAML")
        .spEntityId("https://sp.example.com")
        .acsUrl("https://sp.example.com/acs")
        .configured(true)
        .build();
  }
}
