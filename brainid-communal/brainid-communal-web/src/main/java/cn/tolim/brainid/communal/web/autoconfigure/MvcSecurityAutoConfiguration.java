package cn.tolim.brainid.communal.web.autoconfigure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

@AutoConfiguration
@EnableWebSecurity
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MvcSecurityAutoConfiguration {
    static final String[] protectedUrls = {
            "/actuator",
            "/actuator/**",
            "/swagger-ui",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs",
            "/v3/api-docs/**"
    };
    private static final Logger logger = LoggerFactory.getLogger(MvcSecurityAutoConfiguration.class);
    @Value("${spring.security.enabled:true}")
    boolean securityEnabled;

    @Bean
    @Order(1)
    SecurityFilterChain securityFilterChain(HttpSecurity http, @Qualifier("securityProviderManager") ProviderManager securityProviderManager) throws Exception {
        if (this.securityEnabled) {
            http.securityMatcher(protectedUrls)
                    .csrf(Customizer.withDefaults())
                    .authenticationManager(securityProviderManager)
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(protectedUrls).hasRole("MONITOR")
                    )
                    .httpBasic(Customizer.withDefaults());
        } else {
            http.csrf(Customizer.withDefaults())
                    .authorizeHttpRequests(auth -> auth
                    .requestMatchers(protectedUrls).permitAll()
            );
        }
        logger.debug("init securityFilterChain");
        return http.build();
    }

    @Bean(name = "securityUserDetailsService")
    UserDetailsService securityUserDetailsService(
            @Qualifier("passwordEncoder") PasswordEncoder encoder,
            @Value("${spring.security.user.name:}") String username,
            @Value("${spring.security.user.password:}") String password) {
        InMemoryUserDetailsManager userDetailsService = new InMemoryUserDetailsManager();
        if (StringUtils.hasText(username) && StringUtils.hasText(password)) {
            userDetailsService.createUser(User.withUsername(username)
                    .password(encoder.encode(password))
                    .roles("ACTUATOR", "MONITOR")
                    .build());
        } else {
            logger.warn("Management basic authentication has no configured user; "
                    + "protected management endpoints remain closed");
        }
        return userDetailsService;
    }

    @Bean(name = "securityProviderManager")
    ProviderManager securityProviderManager(
            @Qualifier("securityUserDetailsService") UserDetailsService securityUserDetailsService,
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider daoAuthenticationProvider = new DaoAuthenticationProvider(securityUserDetailsService);
        daoAuthenticationProvider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(daoAuthenticationProvider);
    }

}
