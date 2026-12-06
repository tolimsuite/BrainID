package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

@Service
public class MagicLinkService {

    static final String ACCEPTED_MESSAGE =
            "If the account exists, a sign-in link has been sent";

    private static final Logger _logger = LoggerFactory.getLogger(MagicLinkService.class);
    private static final String SEND_SCOPE = "passwordless_magic_link_send";
    private static final String SEND_IP_SCOPE = "passwordless_magic_link_send_ip";
    private static final String CONSUME_SCOPE = "passwordless_magic_link_consume";
    private static final int RESEND_INTERVAL_SECONDS = 60;
    private static final int MAX_SENDS_PER_IP = 10;
    private static final int SEND_IP_WINDOW_SECONDS = 600;
    private static final int MAX_CONSUME_ATTEMPTS = 10;
    private static final int CONSUME_WINDOW_SECONDS = 300;

    private final MagicLinkStore store;
    private final MagicLinkDelivery delivery;
    private final NormalAuthenticationProvider authenticationProvider;
    private final PasswordlessSessionService sessionService;
    private final OtpRateLimiter otpRateLimiter;
    private final Clock clock;
    private final int ttlMinutes;

    public MagicLinkService(MagicLinkStore store,
                            MagicLinkDelivery delivery,
                            NormalAuthenticationProvider authenticationProvider,
                            PasswordlessSessionService sessionService,
                            OtpRateLimiter otpRateLimiter,
                            Clock clock,
                            @Value("${brainid.passwordless.magic-link.ttl-minutes:15}")
                            int ttlMinutes) {
        this.store = store;
        this.delivery = delivery;
        this.authenticationProvider = authenticationProvider;
        this.sessionService = sessionService;
        this.otpRateLimiter = otpRateLimiter;
        this.clock = clock;
        this.ttlMinutes = ttlMinutes;
    }

    public void request(String account, String clientIp, String baseUrl) {
        String identifier = normalize(account);
        if (!otpRateLimiter.tryAcquire(SEND_SCOPE, identifier, 1, RESEND_INTERVAL_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Please wait before requesting another sign-in link");
        }
        if (!otpRateLimiter.tryAcquire(SEND_IP_SCOPE, clientIp, MAX_SENDS_PER_IP,
                SEND_IP_WINDOW_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Too many sign-in links were requested");
        }
        UserInfo user = authenticationProvider.loadUserInfo(identifier, "");
        if (user == null || !StringUtils.hasText(user.getEmail())) {
            _logger.debug("Magic link requested for an unknown account or an account without email");
            return;
        }
        String token = PasswordlessTokens.generate();
        Instant now = clock.instant();
        store.insert(new MagicLink(
                UUID.randomUUID().toString(),
                user.getInstId(),
                user.getId(),
                user.getEmail(),
                PasswordlessTokens.sha256Hex(token),
                now.plus(ttlMinutes, ChronoUnit.MINUTES),
                false,
                now,
                null));
        String link = baseUrl + ApiVersion.PREFIX
                + "/sign/passwordless/magic-link/consume?token=" + token;
        try {
            delivery.send(user, link, ttlMinutes);
        } catch (RuntimeException exception) {
            // Delivery failures must not reveal whether the account exists.
            _logger.warn("Magic link delivery failed for user {}", user.getId(), exception);
        }
    }

    public Authentication consume(String token, String clientIp) {
        if (!otpRateLimiter.tryAcquire(CONSUME_SCOPE, clientIp, MAX_CONSUME_ATTEMPTS,
                CONSUME_WINDOW_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Too many sign-in attempts, please try again later");
        }
        if (!StringUtils.hasText(token)) {
            throw invalidLink();
        }
        String tokenHash = PasswordlessTokens.sha256Hex(token);
        MagicLink link = store.findByTokenHash(tokenHash)
                .filter(stored -> CryptoFacade.constantTimeEquals(stored.tokenHash(), tokenHash))
                .orElseThrow(MagicLinkService::invalidLink);
        if (link.used()) {
            throw new ValidationException("MAGIC_LINK_USED",
                    "The sign-in link has already been used");
        }
        Instant now = clock.instant();
        if (!now.isBefore(link.expiresAt())) {
            throw new ValidationException("MAGIC_LINK_EXPIRED",
                    "The sign-in link has expired");
        }
        if (!store.markUsed(link.id(), now)) {
            throw new ValidationException("MAGIC_LINK_USED",
                    "The sign-in link has already been used");
        }
        UserInfo user = authenticationProvider.loadUserInfoById(link.userId());
        if (user == null) {
            throw invalidLink();
        }
        Authentication authentication = sessionService.establish(user);
        otpRateLimiter.reset(CONSUME_SCOPE, clientIp);
        return authentication;
    }

    private static String normalize(String account) {
        String trimmed = account.trim();
        return trimmed.indexOf('@') > 0 ? trimmed.toLowerCase(Locale.ROOT) : trimmed;
    }

    private static ValidationException invalidLink() {
        return new ValidationException("MAGIC_LINK_INVALID",
                "The sign-in link is invalid");
    }
}