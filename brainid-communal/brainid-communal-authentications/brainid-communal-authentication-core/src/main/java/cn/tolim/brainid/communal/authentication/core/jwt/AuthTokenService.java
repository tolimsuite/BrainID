package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.crypto.jwt.Hmac512Service;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import com.nimbusds.jose.JOSEException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;

import java.text.ParseException;

public class AuthTokenService extends AuthJwtService {
    private static final Logger _logger = LoggerFactory.getLogger(AuthTokenService.class);

    AuthJwkConfig authJwkConfig;

    CongressService congressService;

    MomentaryService momentaryService;

    AuthRefreshTokenService refreshTokenService;

    public AuthTokenService(
            AuthJwkConfig authJwkConfig,
            CongressService congressService,
            MomentaryService momentaryService,
            AuthRefreshTokenService refreshTokenService) throws JOSEException {

        this.authJwkConfig = authJwkConfig;

        this.congressService = congressService;

        this.momentaryService = momentaryService;

        this.refreshTokenService = refreshTokenService;

        this.hmac512Service = new Hmac512Service(authJwkConfig.getSecret());

    }

    public AuthJwt genAuthJwt(Authentication authentication) {
        if (authentication == null) {
            throw new IllegalArgumentException("authentication must not be null");
        }
        String refreshToken = refreshTokenService.genRefreshToken(authentication);
        return genAuthJwt(authentication, refreshToken);
    }

    public AuthJwt genAuthJwt(Authentication authentication, String refreshToken) {
        if (authentication == null) {
            throw new IllegalArgumentException("authentication must not be null");
        }
        if (StringUtils.isBlank(refreshToken)) {
            throw new IllegalArgumentException("refreshToken must not be blank");
        }
        _logger.trace("generate JWT Token");
        String accessToken = genJwt(authentication);
        return new AuthJwt(
                accessToken,
                authentication,
                authJwkConfig.getExpires(),
                refreshToken);
    }

    public String genJwt(Authentication authentication) {
        return genJwt(
                authentication,
                authJwkConfig.getIssuer(),
                authJwkConfig.getExpires());
    }

    public String genJwt(String subject) {
        return genJwt(subject, authJwkConfig.getIssuer(), authJwkConfig.getExpires());
    }

    public String genRandomJwt() {
        return genRandomJwt(authJwkConfig.getExpires());
    }

    public String createCongress(Authentication authentication) {
        return createCongress(authentication, CongressAudience.MANAGEMENT);
    }

    public String createCongress(Authentication authentication, CongressAudience audience) {
        String congress = audience.ticketPrefix() + WebContext.genId();
        String refreshToken = refreshTokenService.genRefreshToken(authentication);
        congressService.store(
                congress,
                new AuthJwt(
                        genJwt(authentication),
                        authentication,
                        authJwkConfig.getExpires(),
                        refreshToken)
        );
        return congress;
    }

    public AuthJwt consumeCongress(String congress) {
        return consumeCongress(congress, CongressAudience.MANAGEMENT);
    }

    public AuthJwt consumeCongress(String congress, CongressAudience audience) {
        if (!congress.startsWith(audience.ticketPrefix())) {
            return null;
        }
        return congressService.consume(congress);
    }

    public boolean validateCaptcha(String state, String captcha) {
        try {
            String jwtId = resolveJWTID(state);
            if (StringUtils.isNotBlank(jwtId) && StringUtils.isNotBlank(captcha)) {
                Object momentaryCaptcha = momentaryService.get("", jwtId);
                _logger.debug("captcha : {}, momentary Captcha : {}", captcha, momentaryCaptcha);
                if (!StringUtils.isBlank(captcha) && momentaryCaptcha != null && captcha.equals(momentaryCaptcha.toString())) {
                    momentaryService.remove("", jwtId);
                    return true;
                }
            }
        } catch (ParseException e) {
            _logger.debug("Exception ", e);
        }
        return false;
    }

}
