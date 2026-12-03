package cn.tolim.brainid.communal.crypto.jwt;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class SymmetricCacheService {

    private final Map<String, JwtSigningAndValidationService> validators =
            new ConcurrentHashMap<>();

    public SymmetricCacheService() {
    }

    public JwtSigningAndValidationService getSymmetricValidtor(String clientSecret) {
        if (clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalArgumentException("Client secret must not be blank");
        }
        return validators.computeIfAbsent(clientSecret,
                key -> new SymmetricValidatorBuilder().load(key));
    }

    public class SymmetricValidatorBuilder {

        public JwtSigningAndValidationService load(String key) {
            return new SymmetricSigningAndValidationServiceBuilder().serviceBuilder(key);
        }
    }
}
