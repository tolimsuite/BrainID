package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationDetailsSource;

public class OAuth2AuthenticationDetailsSource implements
        AuthenticationDetailsSource<HttpServletRequest, OAuth2AuthenticationDetails> {

    @Override
    public OAuth2AuthenticationDetails buildDetails(HttpServletRequest context) {
        return new OAuth2AuthenticationDetails(context);
    }

}
