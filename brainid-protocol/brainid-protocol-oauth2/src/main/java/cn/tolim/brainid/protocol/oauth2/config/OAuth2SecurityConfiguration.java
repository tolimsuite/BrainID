package cn.tolim.brainid.protocol.oauth2.config;

import java.util.List;

import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutHandler;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcProviderMetadataCustomizer;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcUserInfoMapper;
import cn.tolim.brainid.protocol.oauth2.security.AuthorizationRequestLoginEntryPoint;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenSecurityContextRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.oidc.web.authentication.OidcLogoutAuthenticationSuccessHandler;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;

@Configuration(proxyBeanMethods = false)
public class OAuth2SecurityConfiguration {

    private static final String OAUTH2_METADATA_PATH = "/.well-known/oauth-authorization-server";
    private static final String OIDC_METADATA_PATH = "/.well-known/openid-configuration";

    @Bean
    @Order(1)
    public SecurityFilterChain oauth2ProtocolSecurityFilterChain(
            HttpSecurity http,
            OAuth2ProtocolProperties properties,
            AuthorizationServerSettings settings,
            RegisteredClientRepository registeredClients,
            OAuth2AuthorizationService authorizations,
            OAuth2AuthorizationConsentService consents,
            OAuth2TokenGenerator<?> tokenGenerator,
            SaTokenSecurityContextRepository securityContextRepository,
            OidcUserInfoMapper userInfoMapper,
            OidcLogoutHandler logoutHandler,
            List<OAuth2ServerMetadataCustomizer> oauth2MetadataCustomizers,
            List<OidcProviderMetadataCustomizer> oidcMetadataCustomizers) throws Exception {
        OAuth2AuthorizationServerConfigurer server = new OAuth2AuthorizationServerConfigurer();
        http.securityMatcher(server.getEndpointsMatcher())
                // SAS endpoints receive session-bound consent submissions, not browser forms from other origins
                .csrf(csrf -> csrf.ignoringRequestMatchers(server.getEndpointsMatcher()))
                .with(server, configurer -> {
                    configurer.registeredClientRepository(registeredClients)
                            .authorizationService(authorizations)
                            .authorizationConsentService(consents)
                            .authorizationServerSettings(settings)
                            .tokenGenerator(tokenGenerator);
                    configurer.deviceAuthorizationEndpoint(Customizer.withDefaults());
                    configurer.pushedAuthorizationRequestEndpoint(Customizer.withDefaults());
                    configurer.authorizationEndpoint(
                            authorization -> authorization.consentPage(properties.consentPage()));
                    configurer.deviceVerificationEndpoint(
                            verification -> verification.consentPage(properties.consentPage()));
                    configurer.authorizationServerMetadataEndpoint(metadata ->
                            metadata.authorizationServerMetadataCustomizer(builder ->
                                    oauth2MetadataCustomizers.forEach(customizer -> customizer.customize(builder))));
                    configurer.oidc(oidc -> {
                        oidc.providerConfigurationEndpoint(provider ->
                                provider.providerConfigurationCustomizer(builder ->
                                        oidcMetadataCustomizers.forEach(customizer -> customizer.customize(builder))));
                        oidc.userInfoEndpoint(userInfo -> userInfo.userInfoMapper(userInfoMapper));
                        oidc.logoutEndpoint(logout ->
                                logout.logoutResponseHandler(logoutResponseHandler(logoutHandler)));
                    });
                })
                .securityContext(security -> security.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(permittedMatchers(settings)).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(
                                new AuthorizationRequestLoginEntryPoint(properties.loginPage()),
                                loginEntryPointMatchers(settings))
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(
            HttpSecurity http,
            OAuth2ProtocolProperties properties,
            SaTokenSecurityContextRepository securityContextRepository) throws Exception {
        http.securityContext(security -> security.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers("/error", "/favicon.ico", "/webjars/**",
                                    "/css/**", "/js/**", "/images/**", "/fonts/**", "/assets/**")
                            .permitAll()
                            .requestMatchers("/actuator/health", "/actuator/health/**")
                            .permitAll();
                    String loginPage = properties.loginPage();
                    if (loginPage.startsWith("/") && !loginPage.contains("?")) {
                        authorize.requestMatchers(loginPage, loginPage + "/**").permitAll();
                    }
                    authorize.anyRequest().authenticated();
                })
                .exceptionHandling(exceptions -> exceptions
                        .defaultAuthenticationEntryPointFor(
                                new LoginUrlAuthenticationEntryPoint(properties.loginPage()),
                                new MediaTypeRequestMatcher(MediaType.TEXT_HTML))
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private static RequestMatcher permittedMatchers(AuthorizationServerSettings settings) {
        return new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, OAUTH2_METADATA_PATH),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, OIDC_METADATA_PATH),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, settings.getJwkSetEndpoint()),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, settings.getOidcLogoutEndpoint()),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, settings.getOidcLogoutEndpoint()));
    }

    private static RequestMatcher loginEntryPointMatchers(AuthorizationServerSettings settings) {
        return new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.GET, settings.getAuthorizationEndpoint()),
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, settings.getAuthorizationEndpoint()),
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.GET, settings.getDeviceVerificationEndpoint()),
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, settings.getDeviceVerificationEndpoint()),
                new MediaTypeRequestMatcher(MediaType.TEXT_HTML));
    }

    private static OidcLogoutAuthenticationSuccessHandler logoutResponseHandler(OidcLogoutHandler logoutHandler) {
        OidcLogoutAuthenticationSuccessHandler handler = new OidcLogoutAuthenticationSuccessHandler();
        handler.setLogoutHandler(logoutHandler);
        return handler;
    }
}