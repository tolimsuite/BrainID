package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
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
public class CibaService {

    public static final int DEFAULT_INTERVAL_SECONDS = 5;

    public static final int INTERVAL_INCREMENT_SECONDS = 5;

    public static final int REQUEST_LIFETIME_SECONDS = 600;

    public static final int MAX_BINDING_MESSAGE_LENGTH = 255;

    private final CibaRepository repository;

    private final UserInfoService userInfoService;

    private final Clock clock;

    @Autowired
    public CibaService(CibaRepository repository, UserInfoService userInfoService) {
        this(repository, userInfoService, Clock.systemUTC());
    }

    CibaService(CibaRepository repository, UserInfoService userInfoService, Clock clock) {
        this.repository = repository;
        this.userInfoService = userInfoService;
        this.clock = clock;
    }

    public CibaViews.Backchannel authenticate(ClientDetails client, String loginHint, Set<String> requestedScopes,
                                              String bindingMessage) {
        if (!client.getAuthorizedGrantTypes().contains(OAuth2Constants.PARAMETER.GRANT_TYPE_CIBA)) {
            throw new UnauthorizedClientException(
                    "The client is not allowed to use the CIBA grant");
        }
        if (StringUtils.isBlank(loginHint)) {
            throw new ValidationException("CIBA_LOGIN_HINT_REQUIRED", "The login hint is required");
        }
        if (requestedScopes.isEmpty()) {
            throw new ValidationException("CIBA_SCOPE_REQUIRED", "A scope hint is required");
        }
        if (!client.getScope().containsAll(requestedScopes)) {
            throw new InvalidScopeException("Requested scope exceeds the client scope", client.getScope());
        }
        if (bindingMessage != null && bindingMessage.length() > MAX_BINDING_MESSAGE_LENGTH) {
            throw new ValidationException("CIBA_BINDING_MESSAGE_INVALID",
                    "The binding message exceeds " + MAX_BINDING_MESSAGE_LENGTH + " characters");
        }
        UserInfo user = resolveUser(client.getInstId(), loginHint);

        String authReqId = Base64URL.encode(CryptoFacade.randomBytes(32)).toString();
        Instant now = clock.instant();
        CibaRequest request = new CibaRequest(
                UUID.randomUUID().toString(),
                client.getInstId(),
                client.getClientId(),
                authReqId,
                user.getId(),
                OAuth2Utils.formatParameterList(requestedScopes),
                bindingMessage,
                AuthorizationState.PENDING,
                DEFAULT_INTERVAL_SECONDS,
                now.plusSeconds(REQUEST_LIFETIME_SECONDS),
                null,
                now);
        repository.insert(request);
        return new CibaViews.Backchannel(
                authReqId, REQUEST_LIFETIME_SECONDS, DEFAULT_INTERVAL_SECONDS, bindingMessage);
    }

    public CibaViews.PendingPage pending(String userId, int page, int size) {
        List<CibaViews.Approval> approvals = new ArrayList<>();
        Instant now = clock.instant();
        for (CibaRequest request : repository.findPendingByUserId(userId)) {
            if (!request.expiresAt().isAfter(now)) {
                // Expired requests must not linger in the approval list.
                repository.markExpired(request.id());
                continue;
            }
            approvals.add(new CibaViews.Approval(
                    request.authReqId(),
                    request.clientId(),
                    new ArrayList<>(OAuth2Utils.parseParameterList(request.scope())),
                    request.bindingMessage(),
                    request.status().name()));
        }
        int from = Math.min(page * size, approvals.size());
        int to = Math.min(from + size, approvals.size());
        return new CibaViews.PendingPage(
                List.copyOf(approvals.subList(from, to)), page, size, approvals.size());
    }

    public CibaViews.Decision decide(String userId, String authReqId, boolean approve) {
        CibaRequest request = findByAuthReqId(authReqId);
        if (!userId.equals(request.userId())) {
            throw new NotFoundException("CIBA_REQUEST_NOT_FOUND",
                    "No CIBA request was found for this user");
        }
        if (request.status() != AuthorizationState.PENDING) {
            throw new ConflictException("CIBA_REQUEST_NOT_PENDING",
                    "The CIBA request is " + request.status().name().toLowerCase(Locale.ROOT));
        }
        if (!request.expiresAt().isAfter(clock.instant())) {
            repository.markExpired(request.id());
            throw new ValidationException("CIBA_REQUEST_EXPIRED", "The CIBA request has expired");
        }
        boolean updated = approve
                ? repository.markApproved(request.id(), userId)
                : repository.markDenied(request.id());
        if (!updated) {
            throw new ConflictException("CIBA_REQUEST_NOT_PENDING",
                    "The CIBA request is no longer pending");
        }
        return new CibaViews.Decision(
                request.authReqId(),
                approve ? AuthorizationState.APPROVED.name() : AuthorizationState.DENIED.name());
    }

    public CibaViews.Approved poll(String clientId, String authReqId) {
        if (StringUtils.isBlank(authReqId)) {
            throw new InvalidGrantException("The authentication request id is missing");
        }
        CibaRequest request = findByAuthReqId(authReqId);
        if (!request.clientId().equals(clientId)) {
            throw new InvalidGrantException("The authentication request id was issued to another client");
        }
        Instant now = clock.instant();
        if (request.status() != AuthorizationState.CONSUMED && !request.expiresAt().isAfter(now)) {
            repository.markExpired(request.id());
            throw new ExpiredTokenException("The authentication request has expired");
        }
        return switch (request.status()) {
            case CONSUMED -> throw new InvalidGrantException(
                    "The authentication request id has already been used");
            case DENIED -> throw new UserDeniedAuthorizationException(
                    "The user denied the backchannel authentication request");
            case EXPIRED -> throw new ExpiredTokenException("The authentication request has expired");
            case APPROVED -> consume(request);
            case PENDING -> pending(request, now);
        };
    }

    private CibaViews.Approved consume(CibaRequest request) {
        String userId = request.userId();
        if (StringUtils.isBlank(userId)) {
            throw new InvalidGrantException("The authentication request has no approving user");
        }
        if (!repository.markConsumed(request.id())) {
            throw new InvalidGrantException("The authentication request id has already been used");
        }
        return new CibaViews.Approved(userId, new LinkedHashSet<>(OAuth2Utils.parseParameterList(request.scope())));
    }

    private CibaViews.Approved pending(CibaRequest request, Instant now) {
        if (request.lastPoll() != null
                && now.isBefore(request.lastPoll().plusSeconds(request.intervalSeconds()))) {
            int interval = request.intervalSeconds() + INTERVAL_INCREMENT_SECONDS;
            repository.updatePoll(request.id(), now, interval);
            throw new SlowDownException("Polling is too frequent; retry after " + interval + " seconds");
        }
        repository.updatePoll(request.id(), now, request.intervalSeconds());
        throw new AuthorizationPendingException("The backchannel authentication request is still pending");
    }

    private CibaRequest findByAuthReqId(String authReqId) {
        if (StringUtils.isBlank(authReqId)) {
            throw new InvalidGrantException("The authentication request id is missing");
        }
        return repository.findByAuthReqId(authReqId)
                .orElseThrow(() -> new InvalidGrantException("The authentication request id is not valid"));
    }

    private UserInfo resolveUser(String instId, String loginHint) {
        UserInfo user = userInfoService.findByUsernameAndInstId(loginHint, instId);
        if (user == null) {
            UserInfo contact = userInfoService.findByEmailMobile(loginHint);
            user = contact != null && Objects.equals(instId, contact.getInstId()) ? contact : null;
        }
        if (user == null) {
            throw new ValidationException("CIBA_USER_NOT_FOUND",
                    "No active user matches the login hint in this institution");
        }
        return user;
    }
}