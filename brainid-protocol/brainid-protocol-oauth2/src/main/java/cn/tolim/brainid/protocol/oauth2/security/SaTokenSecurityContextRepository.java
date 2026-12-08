package cn.tolim.brainid.protocol.oauth2.security;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;

public final class SaTokenSecurityContextRepository implements SecurityContextRepository {

    private final ProtocolTokenExtractor tokenExtractor;
    private final LoginSessionResolver sessionResolver;
    private final SaTokenAuthenticationFactory authenticationFactory;

    public SaTokenSecurityContextRepository(
            ProtocolTokenExtractor tokenExtractor,
            LoginSessionResolver sessionResolver,
            SaTokenAuthenticationFactory authenticationFactory) {
        this.tokenExtractor = tokenExtractor;
        this.sessionResolver = sessionResolver;
        this.authenticationFactory = authenticationFactory;
    }

    @Override
    @SuppressWarnings("deprecation")
    public SecurityContext loadContext(HttpRequestResponseHolder requestResponseHolder) {
        String tokenValue = this.tokenExtractor.extract(requestResponseHolder.getRequest());
        if (tokenValue == null) {
            return SecurityContextHolder.createEmptyContext();
        }
        Optional<LoginSession> session = this.sessionResolver.resolve(tokenValue);
        if (session.isEmpty()) {
            return SecurityContextHolder.createEmptyContext();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(this.authenticationFactory.authenticate(session.get()));
        return context;
    }

    @Override
    public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
        // Sa-Token owns the session; the request-scoped Spring Security context is never persisted here
    }

    @Override
    public boolean containsContext(HttpServletRequest request) {
        String tokenValue = this.tokenExtractor.extract(request);
        return tokenValue != null && this.sessionResolver.resolve(tokenValue).isPresent();
    }
}