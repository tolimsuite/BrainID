package cn.tolim.brainid.communal.security.adapter.token;

import java.util.Optional;

public interface JwtTokenVerifier {

    Optional<String> verify(String token);

    String require(String token);
}