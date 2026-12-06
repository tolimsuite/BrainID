package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.JwtAssertionService;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.JwtBearerTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.ciba.CibaService;
import cn.tolim.brainid.communal.protocol.oauth20.ciba.CibaTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.device.DeviceCodeService;
import cn.tolim.brainid.communal.protocol.oauth20.device.DeviceCodeTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.exchange.TokenExchangeTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.CompositeTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.client.ClientCredentialsTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.AuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.AuthorizationCodeTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.InMemoryAuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.implicit.ImplicitTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.password.ResourceOwnerPasswordTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.refresh.RefreshTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.request.DefaultOAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.util.Assert;

import java.util.ArrayList;
import java.util.List;

public class AbstractEndpoint implements InitializingBean {

    protected final Log logger = LogFactory.getLog(getClass());
    @Autowired
    @Qualifier("oauth20AuthorizationCodeServices")
    protected AuthorizationCodeServices authorizationCodeServices = new InMemoryAuthorizationCodeServices();
    @Autowired
    @Qualifier("oauth20TokenServices")
    protected AuthorizationServerTokenServices tokenServices;
    @Autowired
    @Qualifier("oauth20TokenServices")
    protected DefaultTokenServices resourceServerTokenServices;
    @Autowired
    protected DeviceCodeService deviceCodeService;
    @Autowired
    protected CibaService cibaService;
    @Autowired
    protected JwtAssertionService jwtAssertionService;
    @Autowired
    protected LoginService loginService;
    @Autowired
    @Qualifier("oauth20JdbcClientDetailsService")
    protected ClientDetailsService clientDetailsService;
    @Autowired
    @Qualifier("oAuth2RequestFactory")
    protected OAuth2RequestFactory oAuth2RequestFactory;
    @Autowired
    @Qualifier("oAuth2RequestFactory")
    protected OAuth2RequestFactory defaultOAuth2RequestFactory;
    @Autowired
    protected AppsService appsService;
    @Autowired
    @Qualifier("applicationConfig")
    protected ApplicationConfig applicationConfig;
    @Autowired
    protected MomentaryService momentaryService;
    @Autowired
    @Qualifier("oauth20UserAuthenticationManager")
    AuthenticationManager authenticationManager;
    protected ApplicationAccessGuard applicationAccessGuard = ApplicationAccessGuard.disabled();
    private TokenGranter tokenGranter;

    @Autowired
    protected void setApplicationAccessGuard(ApplicationAccessGuard applicationAccessGuard) {
        this.applicationAccessGuard = applicationAccessGuard;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        if (tokenGranter == null) {

            List<TokenGranter> tokenGranters = new ArrayList<TokenGranter>();
            tokenGranters.add(new AuthorizationCodeTokenGranter(tokenServices, authorizationCodeServices,
                    clientDetailsService, oAuth2RequestFactory));
            tokenGranters.add(new RefreshTokenGranter(tokenServices, clientDetailsService, oAuth2RequestFactory));
            ImplicitTokenGranter implicit = new ImplicitTokenGranter(tokenServices, clientDetailsService, oAuth2RequestFactory);
            tokenGranters.add(implicit);
            tokenGranters.add(new ClientCredentialsTokenGranter(tokenServices, clientDetailsService, oAuth2RequestFactory));
            if (authenticationManager != null) {
                tokenGranters.add(new ResourceOwnerPasswordTokenGranter(authenticationManager, tokenServices,
                        clientDetailsService, oAuth2RequestFactory));
            }
            tokenGranters.add(new DeviceCodeTokenGranter(tokenServices, clientDetailsService,
                    oAuth2RequestFactory, deviceCodeService, loginService, applicationAccessGuard));
            tokenGranters.add(new TokenExchangeTokenGranter(tokenServices, resourceServerTokenServices,
                    clientDetailsService, oAuth2RequestFactory, applicationAccessGuard));
            tokenGranters.add(new CibaTokenGranter(tokenServices, clientDetailsService,
                    oAuth2RequestFactory, cibaService, loginService, applicationAccessGuard));
            tokenGranters.add(new JwtBearerTokenGranter(tokenServices, clientDetailsService,
                    oAuth2RequestFactory, jwtAssertionService));
            tokenGranter = new CompositeTokenGranter(tokenGranters);
        }
        Assert.state(tokenGranter != null, "TokenGranter must be provided");
        Assert.state(clientDetailsService != null, "ClientDetailsService must be provided");
        defaultOAuth2RequestFactory = new DefaultOAuth2RequestFactory(getClientDetailsService());
        if (oAuth2RequestFactory == null) {
            oAuth2RequestFactory = defaultOAuth2RequestFactory;
        }
    }

    protected TokenGranter getTokenGranter() {
        return tokenGranter;
    }

    public void setTokenGranter(TokenGranter tokenGranter) {
        this.tokenGranter = tokenGranter;
    }

    protected OAuth2RequestFactory getOAuth2RequestFactory() {
        return oAuth2RequestFactory;
    }

    public void setOAuth2RequestFactory(OAuth2RequestFactory oAuth2RequestFactory) {
        this.oAuth2RequestFactory = oAuth2RequestFactory;
    }

    protected OAuth2RequestFactory getDefaultOAuth2RequestFactory() {
        return defaultOAuth2RequestFactory;
    }

    protected ClientDetailsService getClientDetailsService() {
        return clientDetailsService;
    }

    public void setClientDetailsService(ClientDetailsService clientDetailsService) {
        this.clientDetailsService = clientDetailsService;
    }

}
