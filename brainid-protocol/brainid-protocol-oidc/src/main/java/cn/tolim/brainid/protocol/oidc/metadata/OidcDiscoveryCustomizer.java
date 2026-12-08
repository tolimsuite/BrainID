package cn.tolim.brainid.protocol.oidc.metadata;

import java.util.List;

import cn.tolim.brainid.protocol.oauth2.oidc.OidcProviderMetadataCustomizer;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.server.authorization.oidc.OidcProviderConfiguration;

public final class OidcDiscoveryCustomizer implements OidcProviderMetadataCustomizer {

    private static final String CLAIMS_SUPPORTED = "claims_supported";

    @Override
    public void customize(OidcProviderConfiguration.Builder builder) {
        builder.scope(OidcScopes.PROFILE)
                .claim(CLAIMS_SUPPORTED, List.of(
                        StandardClaimNames.SUB,
                        StandardClaimNames.NAME,
                        StandardClaimNames.PREFERRED_USERNAME,
                        StandardClaimNames.UPDATED_AT,
                        "account_id"));
    }
}