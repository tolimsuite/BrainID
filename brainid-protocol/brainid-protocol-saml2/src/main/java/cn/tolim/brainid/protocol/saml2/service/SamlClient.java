package cn.tolim.brainid.protocol.saml2.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record SamlClient(
        long clientId,
        String entityId,
        String acsUrl,
        String sloUrl,
        String verifyKeyId,
        boolean requireSignedRequest,
        List<String> verifyCertificates,
        Map<String, String> attributes) {

    public static final String VERIFY_KEY_ID_ATTRIBUTE = "saml2.verify-key-id";
    public static final String REQUIRE_SIGNED_REQUEST_ATTRIBUTE = "saml2.require-signed-request";

    public SamlClient {
        if (clientId <= 0) {
            throw new IllegalArgumentException("clientId must be positive but was " + clientId);
        }
        if (entityId == null || entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        if (acsUrl == null || acsUrl.isBlank()) {
            throw new IllegalArgumentException("acsUrl must not be blank");
        }
        verifyCertificates = verifyCertificates == null ? List.of() : List.copyOf(verifyCertificates);
        Objects.requireNonNull(attributes, "attributes must not be null");
        attributes = Map.copyOf(attributes);
    }

    public SamlClient(
            long clientId,
            String entityId,
            String acsUrl,
            String sloUrl,
            String verifyKeyId,
            boolean requireSignedRequest,
            Map<String, String> attributes) {
        this(clientId, entityId, acsUrl, sloUrl, verifyKeyId, requireSignedRequest, List.of(), attributes);
    }

    public SamlClient(
            long clientId,
            String entityId,
            String acsUrl,
            String sloUrl,
            String verifyKeyId,
            Map<String, String> attributes) {
        this(clientId, entityId, acsUrl, sloUrl, verifyKeyId, false, List.of(), attributes);
    }
}