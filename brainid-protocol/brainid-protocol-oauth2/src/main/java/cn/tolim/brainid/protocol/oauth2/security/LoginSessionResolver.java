package cn.tolim.brainid.protocol.oauth2.security;

import java.util.Optional;

public interface LoginSessionResolver {

    Optional<LoginSession> resolve(String tokenValue);

    void logout(String tokenValue);
}