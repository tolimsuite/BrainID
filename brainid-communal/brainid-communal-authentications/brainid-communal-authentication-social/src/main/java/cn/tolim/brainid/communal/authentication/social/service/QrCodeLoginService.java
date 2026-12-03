package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.social.model.QrCodeViews;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.id.uuid.UUID;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import org.apache.commons.lang3.StringUtils;

import java.io.Serial;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

public class QrCodeLoginService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_SCANNED = "SCANNED";
    public static final String STATUS_AUTHORIZED = "AUTHORIZED";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_INVALID = "INVALID";

    private static final String KEY_PREFIX = "login:qrcode:";
    private static final int EXPIRES_IN_SECONDS = 300;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final MomentaryService momentaryService;
    private final SocialSignOnProviderService providerService;

    public QrCodeLoginService(MomentaryService momentaryService,
                              SocialSignOnProviderService providerService) {
        this.momentaryService = momentaryService;
        this.providerService = providerService;
    }

    public QrCodeViews.Ticket create(String instId, String origin) {
        String ticket = UUID.generate().toString();
        String pollToken = randomToken();
        QrCodeSession session = new QrCodeSession();
        session.instId = instId;
        session.pollToken = pollToken;
        session.status = STATUS_PENDING;
        save(ticket, session);
        String scanUrl = origin + ApiVersion.PREFIX + "/sign/logon/qrcode/scan/" + ticket;
        return new QrCodeViews.Ticket(ticket, pollToken, scanUrl, EXPIRES_IN_SECONDS);
    }

    public String authorizeUrl(String ticket, String userAgent, String origin) {
        QrCodeSession session = get(ticket);
        if (session == null || !STATUS_PENDING.equals(session.status)) {
            return null;
        }
        String provider = resolveProvider(userAgent);
        if (provider == null || providerService.get(session.instId, provider) == null) {
            return null;
        }
        String callbackUri = callbackUrl(origin, provider);
        AuthRequest authRequest = providerService.getAuthRequestWithRedirect(
                session.instId, provider, callbackUri);
        session.provider = provider;
        session.status = STATUS_SCANNED;
        save(ticket, session);
        return authRequest.authorize(ticket);
    }

    public String callbackUrl(String origin, String provider) {
        return origin + ApiVersion.PREFIX + "/sign/logon/oauth20/callback/" + provider;
    }

    public boolean complete(String ticket, AuthJwt token) {
        QrCodeSession session = get(ticket);
        if (session == null
                || (!STATUS_PENDING.equals(session.status) && !STATUS_SCANNED.equals(session.status))) {
            return false;
        }
        session.status = STATUS_AUTHORIZED;
        session.message = null;
        session.token = token;
        save(ticket, session);
        return true;
    }

    public void fail(String ticket, String message) {
        QrCodeSession session = get(ticket);
        if (session == null || STATUS_AUTHORIZED.equals(session.status)) {
            return;
        }
        session.status = STATUS_FAILED;
        session.message = message;
        save(ticket, session);
    }

    public boolean exists(String ticket) {
        return get(ticket) != null;
    }

    public QrCodeViews.Status poll(String ticket, String pollToken) {
        QrCodeSession session = get(ticket);
        if (session == null) {
            return new QrCodeViews.Status(STATUS_EXPIRED, "二维码已过期", null);
        }
        if (!matches(session.pollToken, pollToken)) {
            return new QrCodeViews.Status(STATUS_INVALID, "扫码状态无效", null);
        }
        if (STATUS_AUTHORIZED.equals(session.status)) {
            momentaryService.remove(KEY_PREFIX + ticket, "");
            return new QrCodeViews.Status(STATUS_AUTHORIZED, null, session.token);
        }
        return new QrCodeViews.Status(session.status, session.message, null);
    }

    private String resolveProvider(String userAgent) {
        String agent = userAgent == null ? "" : userAgent.toLowerCase(Locale.ROOT);
        if (agent.contains("wxwork")) {
            return "wecom";
        }
        if (agent.contains("dingtalk")) {
            return "dingtalk";
        }
        if (agent.contains("lark") || agent.contains("feishu")) {
            return "feishu";
        }
        return null;
    }

    private boolean matches(String expected, String actual) {
        if (StringUtils.isBlank(expected) || StringUtils.isBlank(actual)) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private QrCodeSession get(String ticket) {
        if (StringUtils.isBlank(ticket)) {
            return null;
        }
        Object value = momentaryService.get(KEY_PREFIX + ticket, "");
        return value instanceof QrCodeSession session ? session : null;
    }

    private void save(String ticket, QrCodeSession session) {
        momentaryService.put(KEY_PREFIX + ticket, "", session);
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static final class QrCodeSession implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String instId;
        private String pollToken;
        private String status;
        private String provider;
        private String message;
        private AuthJwt token;
    }
}
