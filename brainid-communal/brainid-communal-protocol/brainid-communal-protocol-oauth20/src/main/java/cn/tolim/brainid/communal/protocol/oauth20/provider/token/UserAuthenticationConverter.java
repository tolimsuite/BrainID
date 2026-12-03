package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import org.springframework.security.core.Authentication;

import java.util.Map;

public interface UserAuthenticationConverter {

    final String AUTHORITIES = "authorities";

    final String USERNAME = "user_name";

    Map<String, ?> convertUserAuthentication(Authentication userAuthentication);

    Authentication extractAuthentication(Map<String, ?> map);

}
