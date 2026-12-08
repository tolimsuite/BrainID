package cn.tolim.brainid.protocol.oauth2.config;

import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.oauth2.audit.LoggingProtocolAuditSink;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditListener;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuditSink;
import cn.tolim.brainid.protocol.oauth2.audit.ProtocolAuthenticationFailureEvent;
import cn.tolim.brainid.protocol.oauth2.client.ClientConsentService;
import cn.tolim.brainid.protocol.oauth2.client.ClientRegisteredClientRepository;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageConfiguration;
import cn.tolim.brainid.protocol.oauth2.jwt.CryptoJwkSource;
import cn.tolim.brainid.protocol.oauth2.jwt.CryptoJwtEncoder;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcClaimsProvider;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcClaimsResolver;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutHandler;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutListener;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcTokenCustomizer;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcUserInfoMapper;
import cn.tolim.brainid.protocol.oauth2.security.CryptoPasswordEncoder;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;
import cn.tolim.brainid.protocol.oauth2.security.ProtocolTokenExtractor;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenAuthenticationFactory;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenLoginSessionResolver;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenProtocolTokenExtractor;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenSecurityContextRepository;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenSettings;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.DelegatingOAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2AccessTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2RefreshTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@Import({OAuth2SecurityConfiguration.class, OAuth2WebConfiguration.class, ConsentPageConfiguration.class})
@EnableConfigurationProperties(OAuth2ProtocolProperties.class)
public class OAuth2ProtocolConfiguration {

    @Bean
    @ConditionalOnMissingBean(AuthorizationServerSettings.class)
    public AuthorizationServerSettings authorizationServerSettings(OAuth2ProtocolProperties properties) {
        return AuthorizationServerSettingsFactory.create(properties);
    }

    @Bean
    public ClientSecretMetadataCustomizer clientSecretMetadataCustomizer() {
        return new ClientSecretMetadataCustomizer();
    }

    @Bean
    public CapabilityMetadataCustomizer capabilityMetadataCustomizer() {
        return new CapabilityMetadataCustomizer();
    }

    @Bean
    @ConditionalOnMissingBean(ProtocolAuditSink.class)
    public ProtocolAuditSink protocolAuditSink() {
        return new LoggingProtocolAuditSink();
    }

    @Bean
    public ProtocolAuditListener protocolAuditListener(ProtocolAuditSink auditSink) {
        return new ProtocolAuditListener(auditSink);
    }

    @Bean
    @ConditionalOnMissingBean(AuthenticationEventPublisher.class)
    public AuthenticationEventPublisher authenticationEventPublisher() {
        DefaultAuthenticationEventPublisher publisher = new DefaultAuthenticationEventPublisher();
        // without this mapping the endpoint filters would emit no event for OAuth 2.0 protocol errors
        publisher.setAdditionalExceptionMappings(Map.of(
                OAuth2AuthenticationException.class, ProtocolAuthenticationFailureEvent.class));
        return publisher;
    }

    @Bean
    @ConditionalOnMissingBean(RegisteredClientRepository.class)
    public RegisteredClientRepository registeredClientRepository(
            ClientRepository clients, OAuth2ProtocolProperties properties) {
        return new ClientRegisteredClientRepository(clients, properties);
    }

    @Bean
    @Primary
    public PasswordEncoder clientSecretPasswordEncoder(CryptoFacade cryptoFacade) {
        return new CryptoPasswordEncoder(cryptoFacade.passwordHasher());
    }

    @Bean
    @Primary
    public JwtEncoder jwtEncoder(CryptoFacade cryptoFacade, OAuth2ProtocolProperties properties) {
        // the API JsonMapper serializes longs as strings; JWT numeric date claims must stay numeric
        return new CryptoJwtEncoder(cryptoFacade, properties.signingKeyId(), JsonMapper.builder().build());
    }

    @Bean
    @Primary
    public JWKSource<SecurityContext> jwkSource(CryptoFacade cryptoFacade, OAuth2ProtocolProperties properties) {
        return new CryptoJwkSource(cryptoFacade, properties.signingKeyId());
    }

    @Bean
    @Primary
    public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource, OAuth2ProtocolProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSource(jwkSource).build();
        // resource server validation must reject tokens that this authorization server did not issue
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }

    @Bean
    @ConditionalOnMissingBean(JdbcTemplate.class)
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    @ConditionalOnMissingBean(OAuth2AuthorizationService.class)
    public OAuth2AuthorizationService oauth2AuthorizationService(
            JdbcTemplate jdbcTemplate, RegisteredClientRepository registeredClientRepository) {
        return new JdbcOAuth2AuthorizationService(jdbcTemplate, registeredClientRepository);
    }

    @Bean
    @ConditionalOnMissingBean(OAuth2AuthorizationConsentService.class)
    public OAuth2AuthorizationConsentService oauth2AuthorizationConsentService(ClientRepository clients) {
        // the management platform owns client consent, so the protocol reads and writes the same store
        return new ClientConsentService(clients);
    }

    @Bean
    public OidcClaimsResolver oidcClaimsResolver(List<OidcClaimsProvider> providers) {
        return new OidcClaimsResolver(providers);
    }

    @Bean
    public OidcTokenCustomizer oidcTokenCustomizer(OidcClaimsResolver oidcClaimsResolver) {
        return new OidcTokenCustomizer(oidcClaimsResolver);
    }

    @Bean
    public OidcUserInfoMapper oidcUserInfoMapper(OidcClaimsResolver oidcClaimsResolver) {
        return new OidcUserInfoMapper(oidcClaimsResolver);
    }

    @Bean
    public OidcLogoutHandler oidcLogoutHandler(List<OidcLogoutListener> listeners) {
        return new OidcLogoutHandler(listeners);
    }

    @Bean
    public OAuth2TokenGenerator<?> oauth2TokenGenerator(
            JwtEncoder jwtEncoder, OidcTokenCustomizer oidcTokenCustomizer) {
        JwtGenerator jwtGenerator = new JwtGenerator(jwtEncoder);
        jwtGenerator.setJwtCustomizer(oidcTokenCustomizer);
        return new DelegatingOAuth2TokenGenerator(
                jwtGenerator, new OAuth2AccessTokenGenerator(), new OAuth2RefreshTokenGenerator());
    }

    @Bean
    @ConditionalOnMissingBean(ProtocolTokenExtractor.class)
    public ProtocolTokenExtractor protocolTokenExtractor(OAuth2ProtocolProperties properties) {
        SaTokenConfig config = SaManager.getConfig();
        String tokenName = properties.tokenName() != null ? properties.tokenName() : config.getTokenName();
        return new SaTokenProtocolTokenExtractor(SaTokenSettings.from(tokenName, config));
    }

    @Bean
    @ConditionalOnMissingBean(LoginSessionResolver.class)
    public LoginSessionResolver loginSessionResolver() {
        return new SaTokenLoginSessionResolver();
    }

    @Bean
    public SaTokenAuthenticationFactory saTokenAuthenticationFactory() {
        return new SaTokenAuthenticationFactory();
    }

    @Bean
    public SaTokenSecurityContextRepository saTokenSecurityContextRepository(
            ProtocolTokenExtractor protocolTokenExtractor,
            LoginSessionResolver loginSessionResolver,
            SaTokenAuthenticationFactory saTokenAuthenticationFactory) {
        return new SaTokenSecurityContextRepository(
                protocolTokenExtractor, loginSessionResolver, saTokenAuthenticationFactory);
    }
}