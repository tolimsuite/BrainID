package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.JdbcRadiusAccountingRepository;
import cn.tolim.brainid.communal.data.radius.JdbcRadiusClientRepository;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingRepository;
import cn.tolim.brainid.communal.data.radius.RadiusClientRepository;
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
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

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
    RadiusClientRepository radiusClientRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcRadiusClientRepository(jdbcTemplate);
    }

    @Bean
    RadiusAccountingRepository radiusAccountingRepository(
            JdbcTemplate jdbcTemplate,
            @Value("${brainid.radius.inst-id:}") String instId) {
        return new JdbcRadiusAccountingRepository(jdbcTemplate, instId);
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
    RadiusClientSecrets radiusClientSecrets(
            RadiusClientRepository radiusClientRepository,
            RadiusClientFilter radiusClientFilter,
            @Value("${brainid.radius.inst-id:}") String instId,
            @Value("${brainid.radius.shared-secret:}") String sharedSecret,
            @Value("${brainid.radius.client-secret-key:}") String clientSecretKey) {
        return new RadiusClientSecrets(radiusClientRepository.findActive(instId),
                radiusClientFilter, secret(sharedSecret), clientSecretKey);
    }

    @Bean
    RadiusReplyAttributes radiusReplyAttributes(
            @Value("${brainid.radius.session-timeout-seconds:0}") long sessionTimeoutSeconds,
            @Value("${brainid.radius.filter-id:}") String filterId,
            @Value("${brainid.radius.reply-message:}") String replyMessage) {
        return new RadiusReplyAttributes(sessionTimeoutSeconds, filterId, replyMessage);
    }

    @Bean
    RadiusAuthenticator radiusAuthenticator(
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
            RadiusUserDirectory radiusUserDirectory,
            RadiusDigest radiusDigest,
            @Value("${brainid.radius.inst-id:}") String instId) {
        if (StringUtils.isBlank(instId)) {
            throw new IllegalStateException(
                    "brainid.radius.inst-id is required when brainid.radius.enabled=true");
        }
        return new RadiusAuthenticator(passwordEncoder, radiusUserDirectory, radiusDigest, instId);
    }

    @Bean(destroyMethod = "stop")
    RadiusServer radiusServer(
            @Value("${brainid.radius.address:127.0.0.1}") String address,
            @Value("${brainid.radius.port:1812}") int port,
            RadiusClientSecrets radiusClientSecrets,
            RadiusPapCipher radiusPapCipher,
            RadiusMessageAuthenticator radiusMessageAuthenticator,
            RadiusResponseAuthenticator radiusResponseAuthenticator,
            RadiusAuthenticator radiusAuthenticator,
            RadiusStatusService radiusStatusService,
            RadiusAccountingRepository radiusAccountingRepository,
            RadiusReplyAttributes radiusReplyAttributes) {
        RadiusServer server = new RadiusServer(bind(address, port), radiusClientSecrets,
                radiusPapCipher, radiusMessageAuthenticator, radiusResponseAuthenticator,
                radiusAuthenticator, radiusStatusService, radiusAccountingRepository,
                radiusReplyAttributes);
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