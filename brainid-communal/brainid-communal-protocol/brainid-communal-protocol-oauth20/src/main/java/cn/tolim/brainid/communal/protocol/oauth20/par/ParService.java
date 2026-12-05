package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidScopeException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.RedirectMismatchException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.UnsupportedResponseTypeException;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import com.nimbusds.jose.util.Base64URL;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class ParService {

    public static final int REQUEST_LIFETIME_SECONDS = 90;

    private static final String PASSWORD_PARAMETER = "password";

    private static final String CLIENT_ASSERTION_PARAMETER = "client_assertion";

    private final ParRepository repository;

    private final Clock clock;

    @Autowired
    public ParService(ParRepository repository) {
        this(repository, Clock.systemUTC());
    }

    ParService(ParRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public ParViews.Pushed push(ClientDetails client, Map<String, String> parameters) {
        Set<String> responseTypes = OAuth2Utils.parseParameterList(
                parameters.get(OAuth2Constants.PARAMETER.RESPONSE_TYPE));
        if (!responseTypes.contains(OAuth2Constants.PARAMETER.CODE)
                && !responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN)) {
            throw new UnsupportedResponseTypeException("Unsupported response types: " + responseTypes);
        }
        String redirectUri = parameters.get(OAuth2Constants.PARAMETER.REDIRECT_URI);
        if (!StringUtils.isNotBlank(redirectUri)) {
            throw new InvalidRequestException("A redirect URI must be supplied");
        }
        Set<String> registered = client.getRegisteredRedirectUri();
        if (registered == null || registered.stream().noneMatch(redirectUri::equals)) {
            throw new RedirectMismatchException("The redirect URI is not registered for the client");
        }
        Set<String> scopes = OAuth2Utils.parseParameterList(parameters.get(OAuth2Constants.PARAMETER.SCOPE));
        if (!scopes.isEmpty() && !client.getScope().containsAll(scopes)) {
            throw new InvalidScopeException("Requested scope exceeds the client scope", client.getScope());
        }

        Map<String, String> stored = new LinkedHashMap<>();
        for (Map.Entry<String, String> parameter : parameters.entrySet()) {
            if (!isCredentialParameter(parameter.getKey())) {
                stored.put(parameter.getKey(), parameter.getValue());
            }
        }
        stored.put(OAuth2Constants.PARAMETER.CLIENT_ID, client.getClientId());
        Instant now = clock.instant();
        ParEntry entry = new ParEntry(
                UUID.randomUUID().toString(),
                client.getInstId(),
                client.getClientId(),
                OAuth2Constants.PARAMETER.REQUEST_URI_PREFIX
                        + Base64URL.encode(CryptoFacade.randomBytes(32)),
                new LinkedHashMap<>(stored),
                now.plusSeconds(REQUEST_LIFETIME_SECONDS),
                false,
                now);
        repository.insert(entry);
        return new ParViews.Pushed(entry.requestUri(), REQUEST_LIFETIME_SECONDS);
    }

    public Map<String, String> resolve(String requestUri, String requestedClientId) {
        ParEntry entry = findUsable(requestUri);
        if (StringUtils.isNotBlank(requestedClientId) && !entry.clientId().equals(requestedClientId)) {
            throw new InvalidRequestException("The request_uri was issued to another client");
        }
        return new LinkedHashMap<>(entry.parameters());
    }

    public void markConsumed(String requestUri) {
        ParEntry entry = findUsable(requestUri);
        if (!repository.markConsumed(entry.id())) {
            throw new InvalidRequestException("The request_uri has already been used");
        }
    }

    private ParEntry findUsable(String requestUri) {
        if (!StringUtils.startsWith(requestUri, OAuth2Constants.PARAMETER.REQUEST_URI_PREFIX)) {
            throw new InvalidRequestException("The request_uri is not valid");
        }
        ParEntry entry = repository.findByRequestUri(requestUri)
                .orElseThrow(() -> new InvalidRequestException("The request_uri is unknown"));
        if (entry.consumed()) {
            throw new InvalidRequestException("The request_uri has already been used");
        }
        if (!entry.expiresAt().isAfter(clock.instant())) {
            throw new InvalidRequestException("The request_uri has expired");
        }
        return entry;
    }

    // Credential parameters belong to the client authentication, never to the stored request.
    private static boolean isCredentialParameter(String name) {
        String normalized = name.toLowerCase(Locale.ROOT);
        return normalized.contains("secret")
                || normalized.equals(PASSWORD_PARAMETER)
                || normalized.equals(CLIENT_ASSERTION_PARAMETER);
    }
}