package cn.tolim.brainid.communal.authentication.provider;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

public class AuthenticationProviderFactory extends AbstractAuthenticationProvider {

    private final ConcurrentHashMap<String, AbstractAuthenticationProvider> providers =
            new ConcurrentHashMap<>();

    public AuthenticationProviderFactory() {
    }

    public AuthenticationProviderFactory(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager) {
        this.authenticationRealm = authenticationRealm;
        this.sessionManager = sessionManager;
    }

    @Override
    public Authentication authenticate(LoginCredential authentication) {
        String authType = authentication.getAuthType() == null
                ? "" : authentication.getAuthType().trim().toLowerCase(Locale.ROOT);
        if (!AuthType.isPublic(authType)) {
            throw new BadCredentialsException("Authentication type is not allowed");
        }
        authentication.setAuthType(authType);
        AbstractAuthenticationProvider provider = providers.get(authType + PROVIDER_SUFFIX);
        if (provider == null) {
            throw new BadCredentialsException("Authentication type is not allowed");
        }
        Authentication result = provider.doAuthenticate(authentication);
        if (result == null) {
            throw new BadCredentialsException("Authentication failed");
        }
        return result;
    }

    @Override
    public Authentication authenticateTrusted(LoginCredential authentication) {
        AbstractAuthenticationProvider provider = providers.get(AuthType.TRUSTED + PROVIDER_SUFFIX);
        if (provider == null) {
            throw new BadCredentialsException("Trusted authentication is unavailable");
        }
        Authentication result = provider.doAuthenticate(authentication);
        if (result == null) {
            throw new BadCredentialsException("Trusted authentication failed");
        }
        return result;
    }

    public void addAuthenticationProvider(AbstractAuthenticationProvider provider) {
        providers.put(provider.getProviderName(), provider);
    }

    @Override
    public String getProviderName() {
        return "AuthenticationProviderFactory";
    }

    @Override
    public Authentication doAuthenticate(LoginCredential authentication) {
        return authenticate(authentication);
    }
}
