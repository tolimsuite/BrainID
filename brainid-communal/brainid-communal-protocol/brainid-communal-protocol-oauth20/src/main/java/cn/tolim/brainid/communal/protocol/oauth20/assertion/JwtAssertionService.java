package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidClientException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.InvalidSignatureException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.RsaVerifier;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class JwtAssertionService {

    private static final Set<String> SUPPORTED_ALGORITHMS = Set.of("RS256", "RS384", "RS512");

    private final OAuthClientKeyRepository clientKeyRepository;

    private final JwtReplayRepository replayRepository;

    private final ApplicationConfig applicationConfig;

    private final Clock clock;

    @Autowired
    public JwtAssertionService(OAuthClientKeyRepository clientKeyRepository,
                               JwtReplayRepository replayRepository,
                               ApplicationConfig applicationConfig) {
        this(clientKeyRepository, replayRepository, applicationConfig, Clock.systemUTC());
    }

    JwtAssertionService(OAuthClientKeyRepository clientKeyRepository,
                        JwtReplayRepository replayRepository,
                        ApplicationConfig applicationConfig,
                        Clock clock) {
        this.clientKeyRepository = clientKeyRepository;
        this.replayRepository = replayRepository;
        this.applicationConfig = applicationConfig;
        this.clock = clock;
    }

    public void verifyClientAssertion(ClientDetails client, String assertion) {
        try {
            verify(client, assertion);
        } catch (JwtAssertionFailure failure) {
            throw new InvalidClientException(failure.getMessage());
        }
    }

    public void verifyGrantAssertion(ClientDetails client, String assertion) {
        try {
            verify(client, assertion);
        } catch (JwtAssertionFailure failure) {
            throw new InvalidGrantException(failure.getMessage(), failure);
        }
    }

    private void verify(ClientDetails client, String assertion) {
        SignedJWT jwt = parse(assertion);
        JWSHeader header = jwt.getHeader();
        String algorithm = header.getAlgorithm() == null
                ? null : header.getAlgorithm().getName().toUpperCase(Locale.ROOT);
        if (algorithm == null || !SUPPORTED_ALGORITHMS.contains(algorithm)) {
            throw new JwtAssertionFailure("The assertion algorithm is not supported");
        }
        JWTClaimsSet claims = claims(jwt);
        if (!client.getClientId().equals(claims.getIssuer())) {
            throw new JwtAssertionFailure("The assertion issuer is not the client");
        }
        if (!client.getClientId().equals(claims.getSubject())) {
            throw new JwtAssertionFailure("The assertion subject is not the client");
        }
        if (!acceptedAudiences(client).containsAll(claims.getAudience())) {
            throw new JwtAssertionFailure("The assertion audience is not this provider");
        }
        Instant now = clock.instant();
        Date expiration = claims.getExpirationTime();
        if (expiration == null || !expiration.toInstant().isAfter(now)) {
            throw new JwtAssertionFailure("The assertion has expired");
        }
        Date notBefore = claims.getNotBeforeTime();
        if (notBefore != null && notBefore.toInstant().isAfter(now)) {
            throw new JwtAssertionFailure("The assertion is not yet valid");
        }
        String jti = claims.getJWTID();
        if (StringUtils.isBlank(jti)) {
            throw new JwtAssertionFailure("The assertion has no jti claim");
        }
        verifySignature(jwt, client, header, algorithm);
        // Register only after verification so a forged assertion cannot burn a legitimate jti.
        if (!replayRepository.register(jti, client.getClientId(), client.getInstId(),
                now, expiration.toInstant())) {
            throw new JwtAssertionFailure("The assertion was already used");
        }
    }

    private SignedJWT parse(String assertion) {
        if (StringUtils.isBlank(assertion)) {
            throw new JwtAssertionFailure("The assertion is missing");
        }
        try {
            return SignedJWT.parse(assertion);
        } catch (ParseException exception) {
            throw new JwtAssertionFailure("The assertion is not a signed JWT", exception);
        }
    }

    private static JWTClaimsSet claims(SignedJWT jwt) {
        try {
            return jwt.getJWTClaimsSet();
        } catch (ParseException exception) {
            throw new JwtAssertionFailure("The assertion claims cannot be read", exception);
        }
    }

    private Set<String> acceptedAudiences(ClientDetails client) {
        String base = applicationConfig.getAuthzUri();
        Set<String> audiences = new LinkedHashSet<>();
        audiences.add(base + OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN);
        audiences.add(base);
        if (StringUtils.isNotBlank(client.getIssuer())) {
            audiences.add(client.getIssuer());
        }
        return audiences;
    }

    private void verifySignature(SignedJWT jwt, ClientDetails client, JWSHeader header,
                                 String algorithm) {
        List<OAuthClientKey> keys = signingKeys(client, header.getKeyID(), algorithm);
        if (keys.isEmpty()) {
            throw new JwtAssertionFailure("The client has no usable assertion signing key");
        }
        if (keys.size() > 1) {
            throw new JwtAssertionFailure("The assertion does not identify its signing key");
        }
        try {
            new RsaVerifier(keys.get(0).publicKey(), algorithm)
                    .verify(jwt.getSigningInput(), jwt.getSignature().decode());
        } catch (InvalidSignatureException exception) {
            throw new JwtAssertionFailure("The assertion signature is not valid", exception);
        } catch (IllegalArgumentException | CryptoUnavailableException exception) {
            throw new JwtAssertionFailure(
                    "The client assertion signing key is not usable", exception);
        }
    }

    private List<OAuthClientKey> signingKeys(ClientDetails client, String kid, String algorithm) {
        if (StringUtils.isBlank(client.getInstId())) {
            throw new JwtAssertionFailure("The client has no institution");
        }
        return clientKeyRepository.listActive(client.getInstId(), client.getClientId()).stream()
                .filter(key -> algorithm.equalsIgnoreCase(key.alg()))
                .filter(key -> StringUtils.isBlank(kid) || kid.equals(key.kid()))
                .toList();
    }

    private static final class JwtAssertionFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private JwtAssertionFailure(String message) {
            super(message);
        }

        private JwtAssertionFailure(String message, Throwable cause) {
            super(message, cause);
        }
    }
}