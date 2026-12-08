package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.oauth2.security.SaTokenSecurityContextRepository;
import cn.tolim.brainid.sso.web.SsoAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration(proxyBeanMethods = false)
public class SsoSecurityConfiguration {

    private static final String AUTH_PATH = ApiVersion.path("auth");

    @Bean
    @Order(0)
    public SecurityFilterChain authApiSecurityFilterChain(
            HttpSecurity http,
            SaTokenSecurityContextRepository securityContextRepository,
            SsoAuthenticationEntryPoint authenticationEntryPoint) throws Exception {
        PathPatternRequestMatcher.Builder matcher = PathPatternRequestMatcher.withDefaults();
        http.securityMatcher(AUTH_PATH + "/**")
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/sessions")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/sessions/sms")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/sessions/sms-code")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/sessions/email-code")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/sessions/email")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/password-reset/code")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.POST, AUTH_PATH + "/password-reset")).permitAll()
                        .requestMatchers(matcher.matcher(HttpMethod.OPTIONS, AUTH_PATH + "/**")).permitAll()
                        .anyRequest().authenticated())
                // the auth API is JSON/DELETE only and is called with bearer tokens, not browser forms
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(authenticationEntryPoint));
        return http.build();
    }
}