package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.crypto.constant.ConstsJwt;
import cn.tolim.brainid.communal.crypto.jwt.Hmac512Service;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import org.apache.commons.lang3.StringUtils;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;

import java.text.ParseException;
import java.util.Date;

public class AuthRefreshTokenService extends AuthJwtService {
    private static final Logger _logger = LoggerFactory.getLogger(AuthRefreshTokenService.class);

    private final AuthJwkConfig authJwkConfig;
    private final RefreshTokenRegistry refreshTokenRegistry;

    public AuthRefreshTokenService(AuthJwkConfig authJwkConfig,
                                   RefreshTokenRegistry refreshTokenRegistry)
            throws JOSEException {
        this.authJwkConfig = authJwkConfig;
        this.refreshTokenRegistry = refreshTokenRegistry;

        this.hmac512Service = new Hmac512Service(authJwkConfig.getRefreshSecret());
    }

    public String genRefreshToken(Authentication authentication) {
        _logger.trace("generate Refresh JWT Token");
        SignPrincipal principal = resolvePrincipal(authentication);
        String tokenId = WebContext.genId();
        String refreshToken = buildRefreshToken(principal, tokenId);
        refreshTokenRegistry.register(principal.getSessionId(), tokenId);
        return refreshToken;
    }

    public String rotateRefreshToken(String refreshToken,
                                     Authentication authentication) throws ParseException {
        JWTClaimsSet claims = resolve(refreshToken);
        String sessionId = resolveSessionId(claims);
        String tokenId = claims.getJWTID();
        SignPrincipal principal = resolvePrincipal(authentication);
        if (StringUtils.isAnyBlank(sessionId, tokenId)
                || !sessionId.equals(principal.getSessionId())) {
            throw new RefreshTokenReuseException(sessionId);
        }

        String nextTokenId = WebContext.genId();
        String nextRefreshToken = buildRefreshToken(principal, nextTokenId);
        if (!refreshTokenRegistry.rotate(sessionId, tokenId, nextTokenId)) {
            throw new RefreshTokenReuseException(sessionId);
        }
        return nextRefreshToken;
    }

    public String resolveSessionId(String refreshToken) throws ParseException {
        return resolveSessionId(resolve(refreshToken));
    }

    private String resolveSessionId(JWTClaimsSet claims) {
        Object sessionId = claims.getClaim(ConstsJwt.SESSION_ID);
        return sessionId == null ? null : sessionId.toString();
    }

    private SignPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof SignPrincipal principal)
                || StringUtils.isBlank(principal.getSessionId())) {
            throw new IllegalArgumentException("authentication must contain a session");
        }
        return principal;
    }

    private String buildRefreshToken(SignPrincipal principal, String tokenId) {
        UserInfo userInfo = principal.getUserInfo();
        DateTime currentDateTime = DateTime.now();
        Date expirationTime = currentDateTime
                .plusSeconds(authJwkConfig.getRefreshExpires())
                .toDate();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(authJwkConfig.getIssuer())
                .subject(principal.getUsername())
                .jwtID(tokenId)
                .issueTime(currentDateTime.toDate())
                .expirationTime(expirationTime)
                .claim(ConstsJwt.SESSION_ID, principal.getSessionId())
                .claim(ConstsJwt.LOCALE, userInfo.getLocale())
                .claim(ConstsJwt.KID, Hmac512Service.BRAINID_AUTH_JWK)
                .claim(ConstsJwt.USER_ID, userInfo.getId())
                .claim(ConstsJwt.INST_ID, userInfo.getInstId())
                .build();
        return signedJWT(claims);
    }
}
