package cn.tolim.brainid.protocol.saml2.subject;

import java.util.Objects;
import java.util.Optional;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.service.SamlSubjectResolver;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.core.session.token.SessionInfo;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class SaTokenSamlSubjectResolver implements SamlSubjectResolver {

    public static final String SESSION_TENANT_ID = "tenantId";
    public static final String SESSION_USERNAME = "username";
    public static final String SESSION_DISPLAY_NAME = "displayName";

    private static final int MAX_TOKEN_LENGTH = 512;

    private final LoginSessions sessions;
    private final String tokenName;

    public SaTokenSamlSubjectResolver(LoginSessions sessions, String tokenName) {
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
        if (tokenName == null || tokenName.isBlank()) {
            throw new IllegalArgumentException("tokenName must not be blank");
        }
        this.tokenName = tokenName;
    }

    @Override
    public Optional<ProtocolSubject> currentSubject() {
        return currentLoginId().flatMap(this::toSubject);
    }

    private Optional<String> currentLoginId() {
        Optional<String> sessionLoginId = sessions.current().map(SessionInfo::loginId);
        if (sessionLoginId.isPresent()) {
            return sessionLoginId;
        }
        return requestToken().flatMap(this::loginIdByToken);
    }

    private Optional<String> requestToken() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return Optional.empty();
        }
        HttpServletRequest request = servletAttributes.getRequest();
        return firstNonBlank(
                request.getParameter(tokenName),
                request.getHeader(tokenName),
                tokenFromCookie(request));
    }

    private String tokenFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (tokenName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private Optional<String> loginIdByToken(String tokenValue) {
        String token = tokenValue.strip();
        if (token.isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
            return Optional.empty();
        }
        Object loginId = StpUtil.getLoginIdByToken(token);
        return loginId == null ? Optional.empty() : Optional.of(loginId.toString());
    }

    private Optional<ProtocolSubject> toSubject(String loginId) {
        long accountId;
        try {
            accountId = Long.parseLong(loginId);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        if (accountId <= 0) {
            return Optional.empty();
        }
        SaSession session = StpUtil.getSessionByLoginId(accountId, false);
        if (session == null) {
            return Optional.empty();
        }
        String tenantId = text(session.get(SESSION_TENANT_ID));
        // a SAML assertion carries a tenant claim, so a session without one stays anonymous
        if (tenantId == null) {
            return Optional.empty();
        }
        String username = Objects.requireNonNullElse(text(session.get(SESSION_USERNAME)), loginId);
        String displayName = Objects.requireNonNullElse(text(session.get(SESSION_DISPLAY_NAME)), username);
        return Optional.of(new ProtocolSubject(accountId, tenantId, username, displayName));
    }

    private static Optional<String> firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().strip();
        return text.isEmpty() ? null : text;
    }
}