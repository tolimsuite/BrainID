package cn.tolim.brainid.communal.data.audit.mask;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SensitiveDataMaskerTest {

    private final SensitiveDataMasker masker = new SensitiveDataMasker(List.of());

    @Test
    void masksSensitiveKeysRecursivelyInsideMapsAndLists() {
        Map<String, Object> masked = masker.mask(Map.of(
                "username", "ada",
                "Password", "p4ss",
                "profile", Map.of("appLoginPassword", "app-secret", "nickname", "ada"),
                "sessions", List.of(Map.of("tokenHash", "abc123", "ip", "10.0.0.1"))));

        assertThat(masked.get("username")).isEqualTo("ada");
        assertThat(masked.get("Password")).isEqualTo(SensitiveDataMasker.MASKED_VALUE);
        Map<?, ?> profile = (Map<?, ?>) masked.get("profile");
        assertThat(profile.get("appLoginPassword")).isEqualTo(SensitiveDataMasker.MASKED_VALUE);
        assertThat(profile.get("nickname")).isEqualTo("ada");
        Map<?, ?> session = (Map<?, ?>) ((List<?>) masked.get("sessions")).getFirst();
        assertThat(session.get("tokenHash")).isEqualTo(SensitiveDataMasker.MASKED_VALUE);
        assertThat(session.get("ip")).isEqualTo("10.0.0.1");
    }

    @Test
    void matchesCompoundKeysCaseInsensitivelyAndIgnoresSeparators() {
        Map<String, Object> masked = masker.mask(Map.of(
                "X-Authorization", "Bearer abc",
                "Set-Cookie", "sid=1",
                "client_secret", "abc",
                "PRIVATE_KEY", "key",
                "credentialId", "cred-1",
                "eventType", "USER_CREATED",
                "path", "/apis/brainid.tolim.cn/v1alpha1/users"));

        assertThat(masked).containsEntry("X-Authorization", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("Set-Cookie", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("client_secret", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("PRIVATE_KEY", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("credentialId", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("eventType", "USER_CREATED")
                .containsEntry("path", "/apis/brainid.tolim.cn/v1alpha1/users");
    }

    @Test
    void leavesNonSensitiveValuesUntouched() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("count", 3);
        values.put("enabled", true);
        values.put("roles", List.of("admin", "auditor"));

        assertThat(masker.mask(values)).containsExactlyEntriesOf(values);
    }

    @Test
    void keepsNullSensitiveValuesNull() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("password", null);

        assertThat(masker.mask(values)).containsEntry("password", null);
    }

    @Test
    void masksJsonStringsRecursively() {
        String masked = masker.maskJson("""
                {"user":{"name":"ada","password":"p4ss"},"items":[{"token":"t-1","id":"1"}]}
                """);

        assertThat(masked)
                .contains("\"name\":\"ada\"")
                .contains("\"password\":\"***\"")
                .contains("\"token\":\"***\"")
                .contains("\"id\":\"1\"")
                .doesNotContain("p4ss", "t-1");
    }

    @Test
    void appliesConfiguredExtraPatterns() {
        SensitiveDataMasker configured = new SensitiveDataMasker(List.of("nationalid", "ssn"));

        Map<String, Object> masked = configured.mask(Map.of(
                "nationalId", "123456",
                "ssn", "987654",
                "username", "ada"));

        assertThat(masked).containsEntry("nationalId", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("ssn", SensitiveDataMasker.MASKED_VALUE)
                .containsEntry("username", "ada");
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> masker.maskJson("{not-json"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not valid JSON");
    }
}