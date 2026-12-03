package cn.tolim.brainid.communal.protocol.oauth20.provider.userinfo.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.core.http.RequestTokenUtils;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.beanutils.BeanUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;

@Tag(name = "2-1-OAuth v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class UserInfoEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(UserInfoEndpoint.class);
    @Autowired
    protected AppsService appsService;
    @Autowired
    protected HttpResponseAdapter httpResponseAdapter;
    @Autowired
    @Qualifier("oauth20JdbcClientDetailsService")
    private ClientDetailsService clientDetailsService;
    @Autowired
    @Qualifier("oauth20TokenServices")
    private DefaultTokenServices oauth20tokenServices;
    @Autowired
    private UserInfoService userInfoService;

    @Operation(summary = "OAuth 2.0 用户信息接口", description = "请求参数access_token , header Authorization , token ", method = "GET")
    @RequestMapping(value = OAuth2Constants.ENDPOINT.ENDPOINT_USERINFO, method = {RequestMethod.POST, RequestMethod.GET})
    public void apiV20UserInfo(HttpServletRequest request, HttpServletResponse response) {
        String access_token = RequestTokenUtils.resolveAccessToken(request);
        if (!StringGenerator.uuidMatches(access_token)) {
            httpResponseAdapter.write(response, JsonUtils.toString(accessTokenFormatError(access_token)), "json");
        }

        OAuth2Authentication oAuth2Authentication = null;
        try {
            oAuth2Authentication = oauth20tokenServices.loadAuthentication(access_token);

            String client_id = oAuth2Authentication.getOAuth2Request().getClientId();
            ClientDetails clientDetails =
                    clientDetailsService.loadClientByClientId(client_id, true);

            Apps app = appsService.get(client_id, true);

            AbstractAuthorizeAdapter adapter;
            if (ConstsBoolean.isTrue(app.getIsAdapter())) {
                adapter = (AbstractAuthorizeAdapter) Instance.newInstance(app.getAdapter());
                try {
                    BeanUtils.setProperty(adapter, "clientDetails", clientDetails);
                } catch (IllegalAccessException | InvocationTargetException e) {
                    _logger.error("setProperty error . ", e);
                }
            } else {
                adapter = (AbstractAuthorizeAdapter) new OAuthDefaultUserInfoAdapter(clientDetails);
            }
            adapter.setPrincipal((SignPrincipal) oAuth2Authentication.getUserAuthentication().getPrincipal());
            adapter.setApp(app);

            Object jsonData = adapter.generateInfo();
            httpResponseAdapter.write(response, jsonData.toString(), "json");
        } catch (OAuth2Exception e) {
            HashMap<String, Object> authzException = new HashMap<String, Object>();
            authzException.put(OAuth2Exception.ERROR, e.getOAuth2ErrorCode());
            authzException.put(OAuth2Exception.DESCRIPTION, e.getMessage());
            httpResponseAdapter.write(response, JsonUtils.toString(authzException), "json");
        }
    }

    public HashMap<String, Object> accessTokenFormatError(String access_token) {
        HashMap<String, Object> atfe = new HashMap<String, Object>();
        atfe.put(OAuth2Exception.ERROR, "token Format Invalid");
        atfe.put(OAuth2Exception.DESCRIPTION, "access Token Format Invalid");

        return atfe;
    }

    public UserInfo queryUserInfo(String userId) {
        _logger.debug("userId : " + userId);
        UserInfo userInfo = (UserInfo) userInfoService.findByUsername(userId);
        return userInfo;
    }

    public void setOauth20tokenServices(DefaultTokenServices oauth20tokenServices) {
        this.oauth20tokenServices = oauth20tokenServices;
    }

    public void setUserInfoService(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

}
