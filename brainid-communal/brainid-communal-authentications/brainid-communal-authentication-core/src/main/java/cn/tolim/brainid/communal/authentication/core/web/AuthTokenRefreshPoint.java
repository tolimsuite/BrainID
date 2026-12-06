package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthRefreshTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.RefreshTokenReuseException;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = ApiVersion.PREFIX + "/auth")
public class AuthTokenRefreshPoint {
    private static final Logger _logger = LoggerFactory.getLogger(AuthTokenRefreshPoint.class);

    private final AuthTokenService authTokenService;
    private final AuthRefreshTokenService refreshTokenService;
    private final SessionManager sessionManager;

    public AuthTokenRefreshPoint(AuthTokenService authTokenService,
                                 AuthRefreshTokenService refreshTokenService,
                                 SessionManager sessionManager) {
        this.authTokenService = authTokenService;
        this.refreshTokenService = refreshTokenService;
        this.sessionManager = sessionManager;
    }

    @Operation(summary = "刷新访问令牌")
    @PostMapping(value = {"/token/refresh"})
    public ResponseEntity<?> refresh(
            @RequestParam(name = "refresh_token") String refreshToken) {
        try {
            if (refreshTokenService.validateJwtToken(refreshToken)) {
                String sessionId = refreshTokenService.resolveSessionId(refreshToken);
                if (sessionId == null || sessionId.isBlank()) {
                    return new ResponseEntity<>(
                            new Message<>(Message.FAIL, "Refresh Token Fail !"),
                            HttpStatus.UNAUTHORIZED);
                }
                _logger.trace("Try to  refresh sessionId [{}]", sessionId);
                Session session = sessionManager.refresh(sessionId);
                if (session != null) {
                    try {
                        String nextRefreshToken = refreshTokenService.rotateRefreshToken(
                                refreshToken, session.getAuthentication());
                        AuthJwt authJwt = authTokenService.genAuthJwt(
                                session.getAuthentication(), nextRefreshToken);
                        return new Message<AuthJwt>(authJwt).buildResponse();
                    } catch (RefreshTokenReuseException e) {
                        terminate(sessionId);
                        _logger.warn("Refresh token reuse detected for sessionId [{}]", sessionId);
                    }
                } else {
                    _logger.debug("Session is timeout , sessionId [{}]", sessionId);
                }
            } else {
                _logger.debug("refresh token is not validate .");
            }
        } catch (Exception e) {
            _logger.error("Refresh Exception !", e);
        }
        return new ResponseEntity<>(new Message<>(Message.FAIL, "Refresh Token Fail !"), HttpStatus.UNAUTHORIZED);
    }

    private void terminate(String sessionId) {
        Session session = sessionManager.get(sessionId);
        if (session != null
                && session.getAuthentication().getPrincipal() instanceof SignPrincipal principal) {
            UserInfo userInfo = principal.getUserInfo();
            sessionManager.terminate(
                    sessionId, userInfo.getId(), userInfo.getUsername());
        }
    }
}
