package cn.tolim.brainid.authentication.mfa.webauthn;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class WebAuthnOptionsSerializationTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void serializesRegistrationOptionsAsTheBrowserPublicKeyCredentialCreationOptions() {
        WebAuthnRegistrationOptions options = new WebAuthnRegistrationOptions(
                new WebAuthnRegistrationOptions.RelyingParty("id.example.com", "BrainID"),
                new WebAuthnRegistrationOptions.User("dXNlci1oYW5kbGU", "alice", "Alice Doe"),
                "Y2hhbGxlbmdl",
                List.of(
                        new WebAuthnRegistrationOptions.PublicKeyCredentialParameter("public-key", -7),
                        new WebAuthnRegistrationOptions.PublicKeyCredentialParameter("public-key", -257)),
                60_000,
                List.of(new WebAuthnCredentialDescriptor("public-key", "Y3JlZGVudGlhbA", List.of("internal"))),
                new WebAuthnRegistrationOptions.AuthenticatorSelection("preferred", "required"),
                "none");

        Map<String, Object> json = toMap(options);

        assertThat(path(json, "rp", "id")).isEqualTo("id.example.com");
        assertThat(path(json, "rp", "name")).isEqualTo("BrainID");
        assertThat(path(json, "user", "id")).isEqualTo("dXNlci1oYW5kbGU");
        assertThat(path(json, "user", "name")).isEqualTo("alice");
        assertThat(path(json, "user", "displayName")).isEqualTo("Alice Doe");
        assertThat(path(json, "challenge")).isEqualTo("Y2hhbGxlbmdl");
        assertThat(number(path(json, "timeout"))).isEqualTo(60_000);
        assertThat(path(json, "attestation")).isEqualTo("none");
        assertThat(path(json, "authenticatorSelection", "residentKey")).isEqualTo("preferred");
        assertThat(path(json, "authenticatorSelection", "userVerification")).isEqualTo("required");

        List<Map<String, Object>> parameters = list(json, "pubKeyCredParams");
        assertThat(parameters).extracting(parameter -> path(parameter, "type")).containsOnly("public-key");
        assertThat(parameters).extracting(parameter -> number(path(parameter, "alg")))
                .containsExactly(-7L, -257L);

        List<Map<String, Object>> excluded = list(json, "excludeCredentials");
        assertThat(excluded).singleElement().satisfies(descriptor -> {
            assertThat(path(descriptor, "type")).isEqualTo("public-key");
            assertThat(path(descriptor, "id")).isEqualTo("Y3JlZGVudGlhbA");
            assertThat((Object) descriptor.get("transports")).isEqualTo(List.of("internal"));
        });
    }

    @Test
    void serializesAuthenticationOptionsAsTheBrowserPublicKeyCredentialRequestOptions() {
        WebAuthnAuthenticationOptions options = new WebAuthnAuthenticationOptions(
                "Y2hhbGxlbmdl",
                60_000,
                "id.example.com",
                List.of(new WebAuthnCredentialDescriptor("public-key", "Y3JlZGVudGlhbA", List.of("hybrid"))),
                "preferred");

        Map<String, Object> json = toMap(options);

        assertThat(path(json, "challenge")).isEqualTo("Y2hhbGxlbmdl");
        assertThat(number(path(json, "timeout"))).isEqualTo(60_000);
        assertThat(path(json, "rpId")).isEqualTo("id.example.com");
        assertThat(path(json, "userVerification")).isEqualTo("preferred");
        List<Map<String, Object>> allowed = list(json, "allowCredentials");
        assertThat(allowed).singleElement().satisfies(descriptor -> {
            assertThat(path(descriptor, "id")).isEqualTo("Y3JlZGVudGlhbA");
            assertThat((Object) descriptor.get("transports")).isEqualTo(List.of("hybrid"));
        });
    }

    @Test
    void roundTripsTheStoredCredentialRecordThroughJson() {
        WebAuthnCredentialRecord record = new WebAuthnCredentialRecord(
                "YXR0ZXN0YXRpb25PYmplY3Q", "Y2xpZW50RGF0YUpzb24", List.of("internal", "usb"), true, false, true);

        String json = jsonMapper.writeValueAsString(record);

        assertThat(jsonMapper.readValue(json, WebAuthnCredentialRecord.class)).isEqualTo(record);
    }

    private Map<String, Object> toMap(Object value) {
        return jsonMapper.readValue(jsonMapper.writeValueAsString(value), new TypeReference<>() {
        });
    }

    @SuppressWarnings("unchecked")
    private static Object path(Map<String, Object> json, String... path) {
        Object current = json;
        for (String segment : path) {
            current = ((Map<String, Object>) current).get(segment);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> json, String key) {
        return (List<Map<String, Object>>) json.get(key);
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}