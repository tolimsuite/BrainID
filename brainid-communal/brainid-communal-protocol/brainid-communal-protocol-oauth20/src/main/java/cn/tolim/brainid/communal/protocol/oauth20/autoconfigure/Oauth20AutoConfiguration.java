package cn.tolim.brainid.communal.protocol.oauth20.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.config.oidc.OIDCProviderMetadataDetails;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtEncryptionAndDecryptionService;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.action.ActionHttpHookService;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.scope.ScopePermissionService;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.ClientAssertionAuthenticationFilter;
import cn.tolim.brainid.communal.protocol.oauth20.assertion.JwtAssertionService;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.dpop.DpopProofValidator;
import cn.tolim.brainid.communal.protocol.oauth20.dpop.DpopProofVerifier;
import cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken.OIDCIdTokenEnhancer;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2UserDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.TokenApprovalStore;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.endpoint.OAuth20UserApprovalHandler;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.OAuth2ClientAuthenticator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.client.ClientDetailsUserDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.client.JdbcClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.AuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.InMemoryAuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.RedisAuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.TokenEndpointAuthenticationFilter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.request.DefaultOAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.TokenStore;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.JwtAccessTokenConverter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.RedisTokenStore;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWEAlgorithm;
import jakarta.servlet.Filter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;

@AutoConfiguration
@ComponentScan(basePackages = {
        "cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint",
        "cn.tolim.brainid.communal.protocol.oauth20.provider.userinfo.endpoint",
        "cn.tolim.brainid.communal.protocol.oauth20.provider.approval.controller",
        "cn.tolim.brainid.communal.protocol.oauth20.provider.authentication",
        "cn.tolim.brainid.communal.protocol.oauth20.provider.wellknown.endpoint",
        "cn.tolim.brainid.communal.protocol.oauth20.device",
        "cn.tolim.brainid.communal.protocol.oauth20.par",
        "cn.tolim.brainid.communal.protocol.oauth20.ciba",
        "cn.tolim.brainid.communal.protocol.oauth20.dpop",
        "cn.tolim.brainid.communal.protocol.oauth20.registration",
        "cn.tolim.brainid.communal.protocol.oauth20.assertion"
})
public class Oauth20AutoConfiguration implements InitializingBean {
    private static final Logger _logger = LoggerFactory.getLogger(Oauth20AutoConfiguration.class);

    @Bean
    DpopProofValidator dpopProofValidator(DpopProofVerifier dpopProofVerifier) {
        _logger.debug("DPoP proof validator init.");
        return DpopProofValidator.proofHeader(dpopProofVerifier);
    }

    @Bean
    FilterRegistrationBean<Filter> tokenEndpointAuthenticationFilter() {
        _logger.debug("TokenEndpointAuthenticationFilter init ");
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new TokenEndpointAuthenticationFilter());
        registration.addUrlPatterns(
                OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN + "/" + "*",
                OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_TOKEN + "/" + "*");
        registration.setName("TokenEndpointAuthenticationFilter");
        registration.setOrder(1);
        return registration;
    }

    @Bean
    FilterRegistrationBean<Filter> clientAssertionAuthenticationFilter(
            @Qualifier("oauth20JdbcClientDetailsService")
            JdbcClientDetailsService oauth20JdbcClientDetailsService,
            JwtAssertionService jwtAssertionService) {
        _logger.debug("ClientAssertionAuthenticationFilter init ");
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new ClientAssertionAuthenticationFilter(
                oauth20JdbcClientDetailsService, jwtAssertionService));
        registration.addUrlPatterns(
                OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN + "/" + "*",
                OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_TOKEN + "/" + "*");
        registration.setName("ClientAssertionAuthenticationFilter");
        registration.setOrder(0);
        return registration;
    }

    @Bean(name = "oidcProviderMetadata")
    OIDCProviderMetadataDetails oidcProviderMetadata(
            @Value("${brainid.oidc.metadata.issuer}")
            String issuer,
            @Value("${brainid.oidc.metadata.authorizationEndpoint}")
            URI authorizationEndpoint,
            @Value("${brainid.oidc.metadata.tokenEndpoint}")
            URI tokenEndpoint,
            @Value("${brainid.oidc.metadata.userinfoEndpoint}")
            URI userinfoEndpoint) {
        _logger.debug("OIDC Provider Metadata Details init .");
        OIDCProviderMetadataDetails oidcProviderMetadata = new OIDCProviderMetadataDetails();
        oidcProviderMetadata.setIssuer(issuer);
        oidcProviderMetadata.setAuthorizationEndpoint(authorizationEndpoint);
        oidcProviderMetadata.setTokenEndpoint(tokenEndpoint);
        oidcProviderMetadata.setUserinfoEndpoint(userinfoEndpoint);
        return oidcProviderMetadata;
    }

    @Bean(name = "jwkSetKeyStore")
    JWKSetKeyStore jwkSetKeyStore() {
        JWKSetKeyStore jwkSetKeyStore = new JWKSetKeyStore();
        ClassPathResource classPathResource = new ClassPathResource("/config/keystore.jwks");
        jwkSetKeyStore.setLocation(classPathResource);
        _logger.debug("JWKSet KeyStore init.");
        return jwkSetKeyStore;
    }

    @Bean(name = "jwtSignerValidationService")
    DefaultJwtSigningAndValidationService jwtSignerValidationService(
            @Qualifier("jwkSetKeyStore")
            JWKSetKeyStore jwkSetKeyStore)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        DefaultJwtSigningAndValidationService jwtSignerValidationService =
                new DefaultJwtSigningAndValidationService(jwkSetKeyStore);
        jwtSignerValidationService.setDefaultSignerKeyId("brainid_rsa");
        jwtSignerValidationService.setDefaultSigningAlgorithmName("RS256");
        _logger.debug("JWT Signer and Validation Service init.");
        return jwtSignerValidationService;
    }

    @Bean(name = "jwtEncryptionService")
    DefaultJwtEncryptionAndDecryptionService jwtEncryptionService(
            @Qualifier("jwkSetKeyStore")
            JWKSetKeyStore jwkSetKeyStore)
            throws NoSuchAlgorithmException, InvalidKeySpecException, JOSEException {
        DefaultJwtEncryptionAndDecryptionService jwtEncryptionService =
                new DefaultJwtEncryptionAndDecryptionService(jwkSetKeyStore);
        jwtEncryptionService.setDefaultAlgorithm(JWEAlgorithm.RSA_OAEP_256);
        jwtEncryptionService.setDefaultDecryptionKeyId("brainid_rsa");
        jwtEncryptionService.setDefaultEncryptionKeyId("brainid_rsa");
        _logger.debug("JWT Encryption and Decryption Service init.");
        return jwtEncryptionService;
    }

    @Bean(name = "tokenEnhancer")
    OIDCIdTokenEnhancer tokenEnhancer(
            OIDCProviderMetadataDetails oidcProviderMetadata,
            ClientDetailsService oauth20JdbcClientDetailsService,
            AppsService appsService,
            ActionService actionService,
            ActionHttpHookService actionHttpHookService,
            ScopePermissionService scopePermissionService,
            @Value("${brainid.oauth.scope-permissions.enabled:false}")
            boolean scopePermissionClaimsEnabled) {
        OIDCIdTokenEnhancer tokenEnhancer = new OIDCIdTokenEnhancer();
        tokenEnhancer.setClientDetailsService(oauth20JdbcClientDetailsService);
        tokenEnhancer.setProviderMetadata(oidcProviderMetadata);
        tokenEnhancer.setAppsService(appsService);
        tokenEnhancer.setActionService(actionService);
        tokenEnhancer.setActionHttpHookService(actionHttpHookService);
        tokenEnhancer.setScopePermissionService(scopePermissionService);
        tokenEnhancer.setPermissionClaimsEnabled(scopePermissionClaimsEnabled);
        _logger.debug("OIDC IdToken Enhancer init.");
        return tokenEnhancer;
    }

    @Bean(name = "oauth20AuthorizationCodeServices")
    AuthorizationCodeServices oauth20AuthorizationCodeServices(
            @Value("${brainid.server.persistence}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        _logger.debug("OAuth 2 Authorization Code Services init.");
        AuthorizationCodeServices authorizationCodeServices = null;
        if (persistence == ConstsPersistence.REDIS) {
            authorizationCodeServices = new RedisAuthorizationCodeServices(redisConnFactory);
            _logger.debug("RedisAuthorizationCodeServices");
        } else {
            authorizationCodeServices = new InMemoryAuthorizationCodeServices();
            _logger.debug("InMemoryAuthorizationCodeServices");
        }
        return authorizationCodeServices;
    }

    @Bean(name = "oauth20TokenStore")
    TokenStore oauth20TokenStore(
            @Value("${brainid.server.persistence}") int persistence,
            RedisConnectionFactory redisConnFactory) {
        _logger.debug("OAuth 2 TokenStore init.");
        TokenStore tokenStore = null;
        if (persistence == ConstsPersistence.REDIS) {
            tokenStore = new RedisTokenStore(redisConnFactory);
            _logger.debug("RedisTokenStore");
        } else {
            tokenStore = new InMemoryTokenStore();
            _logger.debug("InMemoryTokenStore");
        }
        return tokenStore;
    }

    @Bean(name = "converter")
    JwtAccessTokenConverter jwtAccessTokenConverter() {
        JwtAccessTokenConverter jwtAccessTokenConverter = new JwtAccessTokenConverter();
        _logger.debug("OAuth 2 Jwt AccessToken Converter init.");
        return jwtAccessTokenConverter;
    }

    @Bean(name = "oauth20JdbcClientDetailsService")
    JdbcClientDetailsService jdbcClientDetailsService(DataSource dataSource, @Qualifier("passwordReciprocal") PasswordEncoder passwordReciprocal) {
        JdbcClientDetailsService clientDetailsService = new JdbcClientDetailsService(dataSource);
        clientDetailsService.setPasswordEncoder(passwordReciprocal);
        _logger.debug("OAuth 2 Jdbc ClientDetails Service init.");
        return clientDetailsService;
    }

    @Bean(name = "oauth20TokenServices")
    DefaultTokenServices defaultTokenServices(
            JdbcClientDetailsService oauth20JdbcClientDetailsService,
            TokenStore oauth20TokenStore,
            OIDCIdTokenEnhancer tokenEnhancer,
            AppsService appsService,
            SessionManager sessionManager) {
        DefaultTokenServices tokenServices = new DefaultTokenServices();
        tokenServices.setClientDetailsService(oauth20JdbcClientDetailsService);
        tokenServices.setTokenEnhancer(tokenEnhancer);
        tokenServices.setTokenStore(oauth20TokenStore);
        tokenServices.setSupportRefreshToken(true);
        tokenServices.setReuseRefreshToken(false);
        tokenServices.setAppsService(appsService);
        tokenServices.setSessionManager(sessionManager);
        _logger.debug("OAuth 2 Token Services init.");
        return tokenServices;
    }

    @Bean(name = "oauth20ApprovalStore")
    TokenApprovalStore tokenApprovalStore(
            TokenStore oauth20TokenStore) {
        TokenApprovalStore tokenApprovalStore = new TokenApprovalStore();
        tokenApprovalStore.setTokenStore(oauth20TokenStore);
        _logger.debug("OAuth 2 Approval Store init.");
        return tokenApprovalStore;
    }

    @Bean(name = "oAuth2RequestFactory")
    DefaultOAuth2RequestFactory oauth2RequestFactory(
            JdbcClientDetailsService oauth20JdbcClientDetailsService) {
        DefaultOAuth2RequestFactory oauth2RequestFactory =
                new DefaultOAuth2RequestFactory(oauth20JdbcClientDetailsService);
        _logger.debug("OAuth 2 Request Factory init.");
        return oauth2RequestFactory;
    }

    @Bean(name = "oauth20UserApprovalHandler")
    OAuth20UserApprovalHandler oauth20UserApprovalHandler(
            JdbcClientDetailsService oauth20JdbcClientDetailsService,
            DefaultOAuth2RequestFactory oAuth2RequestFactory,
            TokenApprovalStore oauth20ApprovalStore
    ) {
        OAuth20UserApprovalHandler userApprovalHandler = new OAuth20UserApprovalHandler();
        userApprovalHandler.setApprovalStore(oauth20ApprovalStore);
        userApprovalHandler.setRequestFactory(oAuth2RequestFactory);
        userApprovalHandler.setClientDetailsService(oauth20JdbcClientDetailsService);
        _logger.debug("OAuth 2 User Approval Handler init.");
        return userApprovalHandler;
    }

    @Bean(name = "oauth20UserAuthenticationManager")
    @Primary
    ProviderManager oauth20UserAuthenticationManager(
            @Qualifier("passwordEncoder")
            PasswordEncoder passwordEncoder,
            LoginService loginRepository
    ) {

        OAuth2UserDetailsService userDetailsService = new OAuth2UserDetailsService();
        userDetailsService.setLoginRepository(loginRepository);

        DaoAuthenticationProvider daoAuthenticationProvider = new DaoAuthenticationProvider(userDetailsService);
        daoAuthenticationProvider.setPasswordEncoder(passwordEncoder);
        ProviderManager authenticationManager = new ProviderManager(daoAuthenticationProvider);
        _logger.debug("OAuth 2 User Authentication Manager init.");
        return authenticationManager;
    }

    @Bean(name = "oauth20ClientAuthenticationManager")
    ProviderManager oauth20ClientAuthenticationManager(
            JdbcClientDetailsService oauth20JdbcClientDetailsService,
            @Qualifier("passwordReciprocal")
            PasswordEncoder passwordReciprocal
    ) {

        ClientDetailsUserDetailsService cientDetailsUserDetailsService =
                new ClientDetailsUserDetailsService(oauth20JdbcClientDetailsService);

        DaoAuthenticationProvider daoAuthenticationProvider = new DaoAuthenticationProvider(cientDetailsUserDetailsService);
        daoAuthenticationProvider.setPasswordEncoder(passwordReciprocal);
        ProviderManager authenticationManager = new ProviderManager(daoAuthenticationProvider);
        _logger.debug("OAuth 2 Client Authentication Manager init.");
        return authenticationManager;
    }

    @Bean
    OAuth2ClientAuthenticator oauth20ClientAuthenticator(
            @Qualifier("oauth20ClientAuthenticationManager") AuthenticationManager authenticationManager) {
        return new OAuth2ClientAuthenticator(authenticationManager);
    }

    @Override
    public void afterPropertiesSet() throws Exception {

    }
}
