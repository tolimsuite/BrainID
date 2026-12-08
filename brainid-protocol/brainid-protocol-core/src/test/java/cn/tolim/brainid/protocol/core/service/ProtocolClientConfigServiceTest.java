package cn.tolim.brainid.protocol.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfigDraft;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;
import cn.tolim.brainid.protocol.core.error.ProtocolErrorCodes;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;
import org.junit.jupiter.api.Test;

class ProtocolClientConfigServiceTest {

    private final InMemoryRepository repository = new InMemoryRepository();
    private final ProtocolClientConfigService service = new ProtocolClientConfigService(repository);

    @Test
    void createsAndUpdatesSamlConfig() {
        ProtocolClientConfig created = service.configure(
                7L,
                ProtocolType.SAML2,
                new ProtocolClientConfigDraft(
                        "https://sp.example.com/metadata",
                        "https://sp.example.com/acs",
                        "https://sp.example.com/slo",
                        "<EntityDescriptor/>",
                        Map.of("nameIdFormat", "persistent")));

        assertThat(created.clientId()).isEqualTo(7L);
        assertThat(created.protocol()).isEqualTo(ProtocolType.SAML2);
        assertThat(created.attributes()).containsEntry("nameIdFormat", "persistent");

        ProtocolClientConfig updated = service.configure(
                7L,
                ProtocolType.SAML2,
                new ProtocolClientConfigDraft(
                        "https://sp.example.com/metadata",
                        "https://sp.example.com/new-acs",
                        null,
                        null,
                        Map.of()));

        assertThat(updated.acsUrl()).isEqualTo("https://sp.example.com/new-acs");
        assertThat(updated.version()).isEqualTo(1);
    }

    @Test
    void rejectsSamlWithoutAcs() {
        assertThatThrownBy(() -> service.configure(
                        7L,
                        ProtocolType.SAML2,
                        new ProtocolClientConfigDraft("https://sp.example.com/metadata", null, null, null, Map.of())))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("acsUrl")
                .extracting(error -> ((ValidationException) error).getCode())
                .isEqualTo(ProtocolErrorCodes.INVALID_CLIENT_CONFIG);
    }

    @Test
    void rejectsFragmentInAcsUrl() {
        assertThatThrownBy(() -> service.configure(
                        7L,
                        ProtocolType.SAML2,
                        new ProtocolClientConfigDraft(
                                "https://sp.example.com/metadata",
                                "https://sp.example.com/acs#fragment",
                                null,
                                null,
                                Map.of())))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("fragment");
    }

    @Test
    void allowsCasWithoutExtraFields() {
        ProtocolClientConfig config = service.configure(
                7L, ProtocolType.CAS, new ProtocolClientConfigDraft(null, null, null, null, Map.of()));
        assertThat(config.protocol()).isEqualTo(ProtocolType.CAS);
    }

    private static final class InMemoryRepository implements ProtocolClientConfigRepository {

        private final Map<String, ProtocolClientConfig> configs = new LinkedHashMap<>();
        private long nextId = 1;

        @Override
        public Optional<ProtocolClientConfig> find(long clientId, ProtocolType protocol) {
            return Optional.ofNullable(configs.get(key(clientId, protocol)));
        }

        @Override
        public java.util.List<ProtocolClientConfig> findByProtocol(ProtocolType protocol) {
            return configs.values().stream().filter(config -> config.protocol() == protocol).toList();
        }

        @Override
        public ProtocolClientConfig create(long clientId, ProtocolType protocol, ProtocolClientConfigDraft draft) {
            ProtocolClientConfig config = new ProtocolClientConfig(
                    nextId++,
                    clientId,
                    protocol,
                    draft.entityId(),
                    draft.acsUrl(),
                    draft.sloUrl(),
                    draft.metadataXml(),
                    draft.attributes(),
                    Instant.EPOCH,
                    Instant.EPOCH,
                    0);
            configs.put(key(clientId, protocol), config);
            return config;
        }

        @Override
        public ProtocolClientConfig update(ProtocolClientConfig config, ProtocolClientConfigDraft draft) {
            ProtocolClientConfig updated = new ProtocolClientConfig(
                    config.id(),
                    config.clientId(),
                    config.protocol(),
                    draft.entityId(),
                    draft.acsUrl(),
                    draft.sloUrl(),
                    draft.metadataXml(),
                    draft.attributes(),
                    config.createdAt(),
                    Instant.EPOCH.plusSeconds(1),
                    config.version() + 1);
            configs.put(key(config.clientId(), config.protocol()), updated);
            return updated;
        }

        private static String key(long clientId, ProtocolType protocol) {
            return clientId + ":" + protocol.databaseValue();
        }
    }
}