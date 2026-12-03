package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthConfig;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeComRequest;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.entity.SocialsProviderLogin;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class SocialSignOnProviderService {
    private static final Logger _logger = LoggerFactory.getLogger(SocialSignOnProviderService.class);
    private static final String SELECT_STATEMENT =
            "select * from brainid_socials_provider where instid = ? and status = 1 order by sortindex";
    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("wechatopen", "wecom", "dingtalk", "feishu");
    private static final Cache<String, SocialsProviderLogin> SOCIALS_PROVIDER_LOGIN_STORE =
            Caffeine.newBuilder().expireAfterWrite(60, TimeUnit.MINUTES).build();

    private final ConcurrentHashMap<String, SocialsProvider> socialSignOnProviderMaps =
            new ConcurrentHashMap<>();
    private final JdbcTemplate jdbcTemplate;

    public SocialSignOnProviderService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public static boolean isSupported(String provider) {
        return provider != null && SUPPORTED_PROVIDERS.contains(provider.toLowerCase(Locale.ROOT));
    }

    private static String normalizeProvider(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new AuthException("Provider must not be blank");
        }
        return provider.toLowerCase(Locale.ROOT);
    }

    private static String mapKey(String instId, String provider) {
        return instId + "_" + normalizeProvider(provider);
    }

    public SocialsProvider get(String instId, String provider) {
        return socialSignOnProviderMaps.get(mapKey(instId, provider));
    }

    public String getRedirectUri(String baseUri, String provider) {
        return baseUri + "/passport/callback/" + provider;
    }

    public AuthRequest getAuthRequest(String instId, String provider, String baseUri) {
        return getAuthRequestWithRedirect(instId, provider, getRedirectUri(baseUri, provider));
    }

    public AuthRequest getAuthRequestWithRedirect(String instId, String provider, String redirectUri) {
        String providerKey = normalizeProvider(provider);
        if (!SUPPORTED_PROVIDERS.contains(providerKey)) {
            throw new AuthException("Unsupported provider: " + provider);
        }
        SocialsProvider socialsProvider = get(instId, provider);
        if (socialsProvider == null) {
            throw new AuthException("Social provider is not configured: " + provider);
        }
        AuthConfig authConfig = AuthConfig.builder()
                .clientId(socialsProvider.getClientId())
                .clientSecret(socialsProvider.getClientSecret())
                .agentId(socialsProvider.getAgentId())
                .redirectUri(redirectUri)
                .build();
        return switch (providerKey) {
            case "wechatopen" -> new AuthWeChatOpenRequest(authConfig);
            case "wecom" -> new AuthWeComRequest(authConfig);
            case "dingtalk" -> new AuthDingTalkRequest(authConfig);
            case "feishu" -> new AuthFeishuRequest(authConfig);
            default -> throw new AuthException("Unsupported provider: " + provider);
        };
    }

    public String getAccountId(String provider, AuthResponse<?> authResponse) {
        if (!SUPPORTED_PROVIDERS.contains(normalizeProvider(provider))) {
            throw new AuthException("Unsupported provider: " + provider);
        }
        if (!(authResponse.getData() instanceof AuthUser authUser)) {
            throw new AuthException("Provider " + provider + " returned no AuthUser");
        }
        _logger.debug("AuthUser {} ({}) from {}", authUser.getUuid(), authUser.getUsername(),
                authUser.getSource());
        return authUser.getUuid();
    }

    public SocialsProviderLogin loadSocials(String instId) {
        SocialsProviderLogin socialsLogin = SOCIALS_PROVIDER_LOGIN_STORE.getIfPresent(instId);
        if (socialsLogin != null) {
            return socialsLogin;
        }
        List<SocialsProvider> providers = jdbcTemplate.query(
                SELECT_STATEMENT, new SocialsProviderRowMapper(), instId);
        List<SocialsProvider> supportedProviders = new ArrayList<>();
        socialsLogin = new SocialsProviderLogin(supportedProviders);
        for (SocialsProvider socialsProvider : providers) {
            if (!isSupported(socialsProvider.getProvider())) {
                _logger.warn("Skipping unsupported social provider {} for institution {}",
                        socialsProvider.getProvider(), instId);
                continue;
            }
            if ("true".equalsIgnoreCase(socialsProvider.getDisplay())) {
                supportedProviders.add(new SocialsProvider(socialsProvider));
            }
            if ("true".equalsIgnoreCase(socialsProvider.getScanCode())) {
                socialsLogin.setQrScan(socialsProvider.getProvider());
            }
            socialSignOnProviderMaps.put(mapKey(instId, socialsProvider.getProvider()), socialsProvider);
        }
        SOCIALS_PROVIDER_LOGIN_STORE.put(instId, socialsLogin);
        return socialsLogin;
    }

    private static final class SocialsProviderRowMapper implements RowMapper<SocialsProvider> {
        @Override
        public SocialsProvider mapRow(ResultSet rs, int rowNum) throws SQLException {
            SocialsProvider socialsProvider = new SocialsProvider();
            socialsProvider.setId(rs.getString("id"));
            socialsProvider.setProvider(rs.getString("provider"));
            socialsProvider.setProviderName(rs.getString("providername"));
            socialsProvider.setIcon(rs.getString("icon"));
            socialsProvider.setClientId(rs.getString("clientid"));
            socialsProvider.setClientSecret(
                    PasswordReciprocal.getInstance().decoder(rs.getString("clientsecret")));
            socialsProvider.setAgentId(rs.getString("agentId"));
            socialsProvider.setDisplay(rs.getString("display"));
            socialsProvider.setSortIndex(rs.getInt("sortindex"));
            socialsProvider.setScanCode(rs.getString("scancode"));
            socialsProvider.setStatus(rs.getInt("status"));
            socialsProvider.setInstId(rs.getString("instid"));
            return socialsProvider;
        }
    }
}
