package cn.tolim.brainid.communal.data.identityprovider;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.risk.RequestInstId;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Optional;

@Service
public class IdentityProviderConfigService {

    private final IdentityProviderConfigStore store;

    public IdentityProviderConfigService(IdentityProviderConfigStore store) {
        this.store = store;
    }

    public List<IdentityProviderConfig> list(String instId, int limit, int offset) {
        return store.list(instId, limit, offset);
    }

    public long count(String instId) {
        return store.count(instId);
    }

    public Optional<IdentityProviderConfig> find(String instId, IdentityProviderType type) {
        return store.find(instId, type);
    }

    public IdentityProviderConfig upsert(IdentityProviderConfig config) {
        return store.upsert(config);
    }

    public Optional<IdentityProviderRuntimeConfig> runtimeConfig(String instId,
                                                                IdentityProviderType type) {
        return store.find(instId, type)
                .filter(config -> config.status() == ConstsStatus.ACTIVE)
                .map(config -> new IdentityProviderRuntimeConfig(config.endpoint(),
                        IdentityProviderSecretCipher.decrypt(config.apiKeyCiphertext()),
                        config.timeoutSeconds()));
    }

    public Optional<IdentityProviderRuntimeConfig> currentRuntimeConfig(IdentityProviderType type) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        // Scheduled jobs and unit tests invoke the providers without a servlet request.
        if (!(attributes instanceof ServletRequestAttributes servletAttributes)) {
            return Optional.empty();
        }
        String instId = RequestInstId.resolve(servletAttributes.getRequest());
        if (instId == null) {
            return Optional.empty();
        }
        return runtimeConfig(instId, type);
    }
}