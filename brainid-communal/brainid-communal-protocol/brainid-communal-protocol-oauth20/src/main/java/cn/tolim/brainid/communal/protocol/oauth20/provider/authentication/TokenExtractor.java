package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;

public interface TokenExtractor {

    Authentication extract(HttpServletRequest request);

}
