package cn.tolim.brainid.sso.radius;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.nio.charset.StandardCharsets;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "brainid.radius", name = "enabled", havingValue = "true")
public class RadiusConfiguration {

    @Bean
    @ConditionalOnMissingBean(RadiusDigest.class)
    RadiusDigest radiusDigest() {
        throw new IllegalStateException(
                "RADIUS PAP requires MD5 and HMAC-MD5 per RFC 2865, and .agents/rules/encryption.md "
                        + "prohibits MD5 in application code. Supply a RadiusDigest bean from an "
                        + "approved module or disable brainid.radius.enabled.");
    }

    @Bean
    RadiusPapCipher radiusPapCipher(RadiusDigest radiusDigest) {
        return new RadiusPapCipher(radiusDigest);
    }

    @Bean
    RadiusMessageAuthenticator radiusMessageAuthenticator(RadiusDigest radiusDigest) {
        return new RadiusMessageAuthenticator(radiusDigest);
    }

    @Bean
    RadiusResponseAuthenticator radiusResponseAuthenticator(RadiusDigest radiusDigest) {
        return new RadiusResponseAuthenticator(radiusDigest);
    }

    @Bean
    RadiusUserDirectory radiusUserDirectory(JdbcTemplate jdbcTemplate) {
        return new JdbcRadiusUserDirectory(jdbcTemplate);
    }

    @Bean
    RadiusClientFilter radiusClientFilter(
            @Value("${brainid.radius.allowed-clients:}") String allowedClients) {
        List<String> subnets = Arrays.stream(allowedClients.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
        if (subnets.isEmpty()) {
            throw new IllegalStateException(
                    "brainid.radius.allowed-clients is required when brainid.radius.enabled=true");
        }
        return new RadiusClientFilter(subnets);
    }

    @Bean
    RadiusAuthenticator radiusAuthenticator(
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
            RadiusUserDirectory radiusUserDirectory,
            @Value("${brainid.radius.inst-id:}") String instId) {
        if (StringUtils.isBlank(instId)) {
            throw new IllegalStateException(
                    "brainid.radius.inst-id is required when brainid.radius.enabled=true");
        }
        return new RadiusAuthenticator(passwordEncoder, radiusUserDirectory, instId);
    }

    @Bean(destroyMethod = "stop")
    RadiusServer radiusServer(
            @Value("${brainid.radius.address:127.0.0.1}") String address,
            @Value("${brainid.radius.port:1812}") int port,
            @Value("${brainid.radius.shared-secret:}") String sharedSecret,
            RadiusPapCipher radiusPapCipher,
            RadiusMessageAuthenticator radiusMessageAuthenticator,
            RadiusResponseAuthenticator radiusResponseAuthenticator,
            RadiusAuthenticator radiusAuthenticator,
            RadiusClientFilter radiusClientFilter,
            RadiusStatusService radiusStatusService) {
        RadiusServer server = new RadiusServer(bind(address, port), secret(sharedSecret),
                radiusPapCipher, radiusMessageAuthenticator, radiusResponseAuthenticator,
                radiusAuthenticator, radiusClientFilter, radiusStatusService);
        server.start();
        return server;
    }

    private static DatagramSocket bind(String address, int port) {
        try {
            return new DatagramSocket(port, InetAddress.getByName(address));
        } catch (SocketException | UnknownHostException exception) {
            throw new IllegalStateException(
                    "RADIUS server could not bind UDP " + address + ":" + port, exception);
        }
    }

    private static byte[] secret(String configured) {
        if (StringUtils.isBlank(configured)) {
            throw new IllegalStateException(
                    "brainid.radius.shared-secret is required when brainid.radius.enabled=true");
        }
        if (configured.length() < 16) {
            throw new IllegalStateException(
                    "brainid.radius.shared-secret must be at least 16 characters");
        }
        return configured.getBytes(StandardCharsets.UTF_8);
    }
}