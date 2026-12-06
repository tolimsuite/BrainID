package cn.tolim.brainid.communal.protocol.oauth20.signing;

import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import com.nimbusds.jose.JWSAlgorithm;

public record ManagedSigningKey(
        String keyId,
        JWSAlgorithm algorithm,
        DefaultJwtSigningAndValidationService signingService) {
}