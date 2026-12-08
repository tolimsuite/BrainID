package cn.tolim.brainid.authentication.core.provider;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.communal.core.error.NotFoundException;

public final class ExternalAuthenticationProviders {

    private final Map<String, ExternalAuthenticationProvider> providers;

    public ExternalAuthenticationProviders(List<ExternalAuthenticationProvider> providers) {
        this.providers = providers.stream().collect(Collectors.toUnmodifiableMap(
                ExternalAuthenticationProvider::provider,
                Function.identity(),
                ExternalAuthenticationProviders::duplicateProvider));
    }

    public ExternalAuthenticationProvider require(String provider) {
        ExternalAuthenticationProvider found = providers.get(provider);
        if (found == null) {
            throw new NotFoundException(
                    AuthenticationErrorCodes.UNKNOWN_AUTHENTICATION_PROVIDER,
                    "unknown authentication provider: " + provider);
        }
        return found;
    }

    public Collection<ExternalAuthenticationProvider> all() {
        return providers.values();
    }

    private static ExternalAuthenticationProvider duplicateProvider(
            ExternalAuthenticationProvider first, ExternalAuthenticationProvider second) {
        throw new IllegalArgumentException("duplicate authentication provider: " + first.provider());
    }
}