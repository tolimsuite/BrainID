package cn.tolim.brainid.protocol.oauth2.audit;

import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AbstractAuthenticationEvent;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenIntrospection;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationGrantAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenIntrospectionAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenRevocationAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;

public final class ProtocolAuditListener implements ApplicationListener<AbstractAuthenticationEvent> {

    private final ProtocolAuditSink sink;

    public ProtocolAuditListener(ProtocolAuditSink sink) {
        this.sink = sink;
    }

    @Override
    public void onApplicationEvent(AbstractAuthenticationEvent event) {
        if (event instanceof AuthenticationSuccessEvent success) {
            onSuccess(success.getAuthentication());
        } else if (event instanceof AbstractAuthenticationFailureEvent failure) {
            onFailure(failure.getAuthentication(), failure.getException());
        }
    }

    private void onSuccess(Authentication authentication) {
        if (authentication instanceof OAuth2TokenRevocationAuthenticationToken revocation) {
            record(ProtocolAuditCodes.TOKEN_REVOKED, ProtocolAuditOutcome.SUCCEEDED,
                    clientId(revocation.getPrincipal()), null, null);
        } else if (authentication instanceof OAuth2TokenIntrospectionAuthenticationToken introspection) {
            record(ProtocolAuditCodes.TOKEN_INTROSPECTED, ProtocolAuditOutcome.SUCCEEDED,
                    clientId(introspection.getPrincipal()), null, activeState(introspection.getTokenClaims()));
        } else if (authentication instanceof OidcLogoutAuthenticationToken logout) {
            record(ProtocolAuditCodes.SESSION_LOGGED_OUT, ProtocolAuditOutcome.SUCCEEDED,
                    logoutClientId(logout), logoutSubject(logout), null);
        } else if (authentication instanceof OAuth2AuthorizationGrantAuthenticationToken grant) {
            record(ProtocolAuditCodes.TOKEN_ISSUED, ProtocolAuditOutcome.SUCCEEDED,
                    clientId(grant.getPrincipal()), null, grant.getGrantType().getValue());
        }
    }

    private void onFailure(Authentication authentication, AuthenticationException exception) {
        String detail = errorCode(exception);
        if (authentication instanceof OAuth2ClientAuthenticationToken client) {
            record(ProtocolAuditCodes.CLIENT_AUTHENTICATION_REJECTED, ProtocolAuditOutcome.REJECTED,
                    clientId(client), null, detail);
        } else if (authentication instanceof OAuth2AuthorizationGrantAuthenticationToken grant) {
            record(ProtocolAuditCodes.TOKEN_REQUEST_REJECTED, ProtocolAuditOutcome.REJECTED,
                    clientId(grant.getPrincipal()), null, grant.getGrantType().getValue() + ":" + detail);
        } else if (authentication instanceof OAuth2TokenIntrospectionAuthenticationToken
                || authentication instanceof OAuth2TokenRevocationAuthenticationToken) {
            record(ProtocolAuditCodes.TOKEN_REQUEST_REJECTED, ProtocolAuditOutcome.REJECTED,
                    clientId(authentication.getPrincipal()), null, detail);
        } else if (authentication instanceof OidcLogoutAuthenticationToken logout) {
            record(ProtocolAuditCodes.SESSION_LOGOUT_REJECTED, ProtocolAuditOutcome.REJECTED,
                    logoutClientId(logout), null, detail);
        }
    }

    private void record(String code, ProtocolAuditOutcome outcome, String clientId, String subjectId, String detail) {
        this.sink.record(new ProtocolAuditEvent(code, outcome, clientId, subjectId, detail));
    }

    private static String clientId(Object principal) {
        if (principal instanceof OAuth2ClientAuthenticationToken client && client.getRegisteredClient() != null) {
            return client.getRegisteredClient().getClientId();
        }
        return null;
    }

    private static String logoutClientId(OidcLogoutAuthenticationToken logout) {
        if (logout.getClientId() != null) {
            return logout.getClientId();
        }
        OidcIdToken idToken = logout.getIdToken();
        if (idToken == null || idToken.getAudience().isEmpty()) {
            return null;
        }
        return idToken.getAudience().get(0);
    }

    private static String logoutSubject(OidcLogoutAuthenticationToken logout) {
        OidcIdToken idToken = logout.getIdToken();
        return idToken == null ? null : idToken.getSubject();
    }

    private static String activeState(OAuth2TokenIntrospection claims) {
        if (claims == null) {
            return "unknown";
        }
        return claims.isActive() ? "active" : "inactive";
    }

    private static String errorCode(AuthenticationException exception) {
        if (exception instanceof OAuth2AuthenticationException oauth2) {
            return oauth2.getError().getErrorCode();
        }
        return exception.getClass().getSimpleName();
    }
}