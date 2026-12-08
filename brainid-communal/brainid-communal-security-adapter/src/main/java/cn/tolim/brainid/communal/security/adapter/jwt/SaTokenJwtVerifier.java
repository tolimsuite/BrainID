package cn.tolim.brainid.communal.security.adapter.jwt;

import java.util.Optional;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;

public class SaTokenJwtVerifier implements JwtTokenVerifier {

    private static final String INVALID_TOKEN_CODE = "INVALID_TOKEN";

    private final String secretKey;
    private final String loginType;

    public SaTokenJwtVerifier(JwtAdapterProperties properties) {
        this.secretKey = properties.secretKey();
        this.loginType = properties.loginType();
    }

    @Override
    public Optional<String> verify(String token) {
        // SaJwtUtil answers a blank token with a Hutool assertion instead of a SaJwtException.
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            // getLoginId checks the signature, the login type, and the expiry claim.
            Object loginId = SaJwtUtil.getLoginId(token, loginType, secretKey);
            return loginId == null ? Optional.empty() : Optional.of(loginId.toString());
        } catch (SaJwtException e) {
            return Optional.empty();
        }
    }

    @Override
    public String require(String token) {
        return verify(token)
                .orElseThrow(() -> new UnauthorizedException(INVALID_TOKEN_CODE, "invalid token"));
    }
}