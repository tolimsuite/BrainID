package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.JwtAccessTokenConverter;
import io.swagger.v3.oas.annotations.Operation;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.security.Principal;
import java.util.Map;

@ConditionalOnProtocolEndpoints
@Controller
public class TokenKeyEndpoint {

    protected final Log logger = LogFactory.getLog(getClass());

    private JwtAccessTokenConverter converter;

    public TokenKeyEndpoint(JwtAccessTokenConverter converter) {
        super();
        this.converter = converter;
    }

    @Operation(summary = "查询 JWT 令牌签名密钥")
    @GetMapping(OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN_KEY)
    @ResponseBody
    public Map<String, String> getKey(Principal principal) {
        if ((principal == null || principal instanceof AnonymousAuthenticationToken) && !converter.isPublic()) {
            throw new AccessDeniedException("You need to authenticate to see a shared key");
        }
        Map<String, String> result = converter.getKey();
        return result;
    }

}
