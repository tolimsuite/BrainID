package cn.tolim.brainid.mgpt.identityprovider;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfig;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderConfigService;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderSecretCipher;
import cn.tolim.brainid.communal.data.identityprovider.IdentityProviderType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class IdentityProviderConfigApplicationService {

    private static final String AGGREGATE = "identity_provider_config";
    private static final int DEFAULT_TIMEOUT_SECONDS = 5;

    private final IdentityProviderConfigService configService;
    private final AuditEventPublisher publisher;
    private final Clock clock;

    public IdentityProviderConfigApplicationService(IdentityProviderConfigService configService,
                                                    AuditEventPublisher publisher,
                                                    Clock clock) {
        this.configService = configService;
        this.publisher = publisher;
        this.clock = clock;
    }

    public IdentityProviderViews.ConfigPage page(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long total = configService.count(currentUser.getInstId());
        List<IdentityProviderViews.ConfigView> rows =
                configService.list(currentUser.getInstId(), window.size(), window.offset())
                        .stream()
                        .map(IdentityProviderConfigApplicationService::view)
                        .toList();
        return new IdentityProviderViews.ConfigPage(window.page(), window.size(), total, rows);
    }

    @Transactional
    public IdentityProviderViews.ConfigView save(String typeCode,
                                                 IdentityProviderViews.ConfigRequest request,
                                                 UserInfo currentUser) {
        IdentityProviderType type = type(typeCode);
        String instId = currentUser.getInstId();
        Optional<IdentityProviderConfig> existing = configService.find(instId, type);
        Instant now = clock.instant();
        IdentityProviderConfig config = new IdentityProviderConfig(
                existing.map(IdentityProviderConfig::id).orElse(null),
                instId,
                type,
                request.endpoint().trim(),
                apiKeyCiphertext(request.apiKey(), existing),
                timeoutSeconds(request.timeoutSeconds(), existing),
                status(request.status(), existing),
                existing.map(IdentityProviderConfig::createdBy).orElse(currentUser.getUsername()),
                existing.map(IdentityProviderConfig::createdDate).orElse(now),
                currentUser.getUsername(),
                now);
        IdentityProviderConfig stored = configService.upsert(config);
        publisher.publish(stored.instId(), null, currentUser.getId(), currentUser.getUsername(),
                existing.isPresent()
                        ? "IDENTITY_PROVIDER_CONFIG_UPDATED"
                        : "IDENTITY_PROVIDER_CONFIG_CREATED",
                AGGREGATE, stored.id(),
                Map.of("type", stored.type().code(), "endpoint", stored.endpoint(),
                        "timeoutSeconds", stored.timeoutSeconds(), "status", stored.status(),
                        "apiKeyConfigured", StringUtils.isNotBlank(stored.apiKeyCiphertext())));
        return view(stored);
    }

    private static String apiKeyCiphertext(String apiKey,
                                           Optional<IdentityProviderConfig> existing) {
        if (StringUtils.isBlank(apiKey)) {
            return existing.map(IdentityProviderConfig::apiKeyCiphertext).orElse(null);
        }
        return IdentityProviderSecretCipher.encrypt(apiKey);
    }

    private static int timeoutSeconds(Integer timeoutSeconds,
                                      Optional<IdentityProviderConfig> existing) {
        if (timeoutSeconds != null) {
            return timeoutSeconds;
        }
        return existing.map(IdentityProviderConfig::timeoutSeconds)
                .orElse(DEFAULT_TIMEOUT_SECONDS);
    }

    private static int status(Integer status, Optional<IdentityProviderConfig> existing) {
        if (status != null) {
            return status;
        }
        return existing.map(IdentityProviderConfig::status).orElse(ConstsStatus.ACTIVE);
    }

    private static IdentityProviderType type(String code) {
        try {
            return IdentityProviderType.fromCode(code);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("IDENTITY_PROVIDER_TYPE_INVALID",
                    "Identity provider type must be face or idv: " + code, exception);
        }
    }

    private static IdentityProviderViews.ConfigView view(IdentityProviderConfig config) {
        return new IdentityProviderViews.ConfigView(
                config.id(),
                config.type().code(),
                config.endpoint(),
                StringUtils.isNotBlank(config.apiKeyCiphertext()),
                config.timeoutSeconds(),
                config.status(),
                config.createdDate(),
                config.modifiedDate());
    }
}