package cn.tolim.brainid.communal.protocol.oauth20.device;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.AuthorizationPendingException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.ExpiredTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidScopeException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.SlowDownException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.UnauthorizedClientException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.UserDeniedAuthorizationException;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import com.nimbusds.jose.util.Base64URL;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Component
public class DeviceCodeService {

    public static final int DEFAULT_INTERVAL_SECONDS = 5;

    public static final int INTERVAL_INCREMENT_SECONDS = 5;

    public static final int DEVICE_CODE_LIFETIME_SECONDS = 600;

    private static final int USER_CODE_LENGTH = 8;

    // Excludes look-alike characters so a user code survives manual transcription.
    private static final char[] USER_CODE_ALPHABET = "BCDFGHJKMNPQRTVWXZ23456789".toCharArray();

    private final DeviceCodeRepository repository;

    private final Clock clock;

    @Autowired
    public DeviceCodeService(DeviceCodeRepository repository) {
        this(repository, Clock.systemUTC());
    }

    DeviceCodeService(DeviceCodeRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public DeviceViews.Authorization grant(ClientDetails client, Set<String> requestedScopes) {
        if (!client.getAuthorizedGrantTypes()
                .contains(OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE)) {
            throw new UnauthorizedClientException(
                    "The client is not allowed to use the device authorization grant");
        }
        Set<String> scopes = requestedScopes.isEmpty()
                ? new LinkedHashSet<>(client.getScope())
                : new LinkedHashSet<>(requestedScopes);
        if (!client.getScope().containsAll(scopes)) {
            throw new InvalidScopeException("Requested scope exceeds the client scope", client.getScope());
        }
        String deviceCode = randomToken();
        String userCode = randomUserCode();
        Instant now = clock.instant();
        DeviceCode entry = new DeviceCode(
                UUID.randomUUID().toString(),
                client.getInstId(),
                client.getClientId(),
                DigestUtils.sha256Hex(deviceCode),
                DigestUtils.sha256Hex(normalizeUserCode(userCode)),
                OAuth2Utils.formatParameterList(scopes),
                null,
                AuthorizationState.PENDING,
                DEFAULT_INTERVAL_SECONDS,
                now.plusSeconds(DEVICE_CODE_LIFETIME_SECONDS),
                null,
                now);
        repository.insert(entry);
        return new DeviceViews.Authorization(
                deviceCode, userCode, DEVICE_CODE_LIFETIME_SECONDS, DEFAULT_INTERVAL_SECONDS);
    }

    public DeviceViews.Approval describe(String instId, String userCode) {
        DeviceCode entry = latest(instId, userCode);
        AuthorizationState status = entry.status();
        if (status == AuthorizationState.PENDING && !entry.expiresAt().isAfter(clock.instant())) {
            // Persist the expiry so the next poll reports expired_token instead of pending.
            repository.markExpired(entry.id());
            status = AuthorizationState.EXPIRED;
        }
        return new DeviceViews.Approval(
                entry.clientId(), scopesOf(entry.scope()), status.name());
    }

    public DeviceViews.Decision decide(String instId, String userId, String userCode, boolean approve) {
        DeviceCode entry = latest(instId, userCode);
        if (entry.status() != AuthorizationState.PENDING) {
            throw new ConflictException("DEVICE_CODE_NOT_PENDING",
                    "The device authorization is " + entry.status().name().toLowerCase(Locale.ROOT));
        }
        if (!entry.expiresAt().isAfter(clock.instant())) {
            repository.markExpired(entry.id());
            throw new ValidationException("DEVICE_CODE_EXPIRED", "The device authorization has expired");
        }
        boolean updated = approve
                ? repository.markApproved(entry.id(), userId)
                : repository.markDenied(entry.id());
        if (!updated) {
            throw new ConflictException("DEVICE_CODE_NOT_PENDING",
                    "The device authorization is no longer pending");
        }
        return new DeviceViews.Decision(
                entry.clientId(), scopesOf(entry.scope()),
                approve ? AuthorizationState.APPROVED.name() : AuthorizationState.DENIED.name());
    }

    public DeviceViews.Approved poll(String clientId, String deviceCode) {
        if (StringUtils.isBlank(deviceCode)) {
            throw new InvalidGrantException("The device code is missing");
        }
        DeviceCode entry = repository.findByDeviceCodeHash(DigestUtils.sha256Hex(deviceCode))
                .orElseThrow(() -> new InvalidGrantException("The device code is not valid"));
        if (!entry.clientId().equals(clientId)) {
            throw new InvalidGrantException("The device code was issued to another client");
        }
        Instant now = clock.instant();
        if (entry.status() != AuthorizationState.CONSUMED && !entry.expiresAt().isAfter(now)) {
            repository.markExpired(entry.id());
            throw new ExpiredTokenException("The device code has expired");
        }
        return switch (entry.status()) {
            case CONSUMED -> throw new InvalidGrantException("The device code has already been used");
            case DENIED -> throw new UserDeniedAuthorizationException("The user denied the device authorization");
            case EXPIRED -> throw new ExpiredTokenException("The device code has expired");
            case APPROVED -> consume(entry);
            case PENDING -> pending(entry, now);
        };
    }

    public static String normalizeUserCode(String value) {
        if (value == null) {
            throw new ValidationException("DEVICE_CODE_INVALID", "The user code is missing");
        }
        StringBuilder normalized = new StringBuilder(USER_CODE_LENGTH);
        for (char character : value.toUpperCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(character) && character < 128) {
                normalized.append(character);
            }
        }
        return normalized.toString();
    }

    private DeviceViews.Approved consume(DeviceCode entry) {
        String userId = entry.userId();
        if (StringUtils.isBlank(userId)) {
            throw new InvalidGrantException("The device authorization has no approving user");
        }
        if (!repository.markConsumed(entry.id())) {
            throw new InvalidGrantException("The device code has already been used");
        }
        return new DeviceViews.Approved(userId, OAuth2Utils.parseParameterList(entry.scope()));
    }

    private DeviceViews.Approved pending(DeviceCode entry, Instant now) {
        if (entry.lastPoll() != null
                && now.isBefore(entry.lastPoll().plusSeconds(entry.intervalSeconds()))) {
            int interval = entry.intervalSeconds() + INTERVAL_INCREMENT_SECONDS;
            repository.updatePoll(entry.id(), now, interval);
            throw new SlowDownException("Polling is too frequent; retry after " + interval + " seconds");
        }
        repository.updatePoll(entry.id(), now, entry.intervalSeconds());
        throw new AuthorizationPendingException("The device authorization is still pending");
    }

    private DeviceCode latest(String instId, String userCode) {
        String normalized = normalizeUserCode(userCode);
        if (normalized.length() != USER_CODE_LENGTH) {
            throw new ValidationException("DEVICE_CODE_INVALID", "The user code is not valid");
        }
        DeviceCode entry = repository.findByUserCodeHash(DigestUtils.sha256Hex(normalized))
                .orElseThrow(() -> new NotFoundException("DEVICE_CODE_NOT_FOUND",
                        "No device authorization was found for this code"));
        // A user code must never reveal or approve another institution's authorization.
        if (!Objects.equals(entry.instId(), instId)) {
            throw new NotFoundException("DEVICE_CODE_NOT_FOUND",
                    "No device authorization was found for this code");
        }
        return entry;
    }

    private static List<String> scopesOf(String scope) {
        return new ArrayList<>(OAuth2Utils.parseParameterList(scope));
    }

    private static String randomToken() {
        return Base64URL.encode(CryptoFacade.randomBytes(32)).toString();
    }

    private static String randomUserCode() {
        byte[] random = CryptoFacade.randomBytes(USER_CODE_LENGTH);
        char[] code = new char[USER_CODE_LENGTH];
        for (int index = 0; index < USER_CODE_LENGTH; index++) {
            code[index] = USER_CODE_ALPHABET[(random[index] & 0xFF) % USER_CODE_ALPHABET.length];
        }
        return new String(code);
    }
}