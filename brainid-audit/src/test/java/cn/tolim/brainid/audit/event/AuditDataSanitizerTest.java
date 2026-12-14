package cn.tolim.brainid.audit.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AuditDataSanitizerTest {

  @Test
  void redactsSensitiveFieldsRecursively() {
    Map<String, Object> parameters =
        Map.of(
            "password",
            "plain-password",
            "nested",
            Map.of(
                "otp", "123456",
                "token", "access-token",
                "profile", Map.of("fullName", "Alice")),
            "values",
            List.of(Map.of("sessionId", "session-1", "account", "alice")));

    Map<String, Object> sanitized = AuditDataSanitizer.sanitizeParameters(parameters);

    assertThat(sanitized.toString())
        .doesNotContain("plain-password", "123456", "access-token", "session-1")
        .contains(AuditDataSanitizer.REDACTED, "Alice", "alice");
  }

  @Test
  void redactsSensitiveFieldsEmbeddedInText() {
    String text =
        "{\"password\":\"plain-password\",\"nested\":{\"verifyCode\":\"654321\"},"
            + "\"authorization\":\"Bearer token-value\",\"account\":\"alice\"}";

    String sanitized = AuditDataSanitizer.sanitizeText(text);

    assertThat(sanitized)
        .doesNotContain("plain-password", "654321", "token-value")
        .contains(AuditDataSanitizer.REDACTED, "alice");
  }

  @Test
  void redactsAssignmentAndHeaderForms() {
    String text =
        "password=plain-password\notp: 123456\nAuthorization: Bearer secret-token\naccount=alice";

    String sanitized = AuditDataSanitizer.sanitizeText(text);

    assertThat(sanitized)
        .doesNotContain("plain-password", "123456", "secret-token")
        .contains(AuditDataSanitizer.REDACTED, "account=alice");
  }
}
