package cn.tolim.brainid.protocol.core.persistence;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfigDraft;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;
import cn.tolim.brainid.protocol.core.error.ProtocolErrorCodes;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisProtocolClientConfigRepository implements ProtocolClientConfigRepository {

    private final ProtocolClientConfigMapper configs;

    public MybatisProtocolClientConfigRepository(ProtocolClientConfigMapper configs) {
        this.configs = configs;
    }

    @Override
    public Optional<ProtocolClientConfig> find(long clientId, ProtocolType protocol) {
        return Optional.ofNullable(findEntity(clientId, protocol)).map(MybatisProtocolClientConfigRepository::toConfig);
    }

    @Override
    public List<ProtocolClientConfig> findByProtocol(ProtocolType protocol) {
        return configs.selectList(Wrappers.<ProtocolClientConfigEntity>lambdaQuery()
                        .eq(ProtocolClientConfigEntity::getProtocol, protocol.databaseValue()))
                .stream()
                .map(MybatisProtocolClientConfigRepository::toConfig)
                .toList();
    }

    @Override
    public ProtocolClientConfig create(long clientId, ProtocolType protocol, ProtocolClientConfigDraft draft) {
        ProtocolClientConfigEntity entity = new ProtocolClientConfigEntity();
        entity.setClientId(clientId);
        entity.setProtocol(protocol.databaseValue());
        applyDraft(entity, draft);
        try {
            configs.insert(entity);
        } catch (DuplicateKeyException e) {
            throw configTaken(clientId, protocol);
        } catch (PersistenceException e) {
            if (isUniqueViolation(e)) {
                throw configTaken(clientId, protocol);
            }
            throw e;
        }
        return toConfig(entity);
    }

    @Override
    public ProtocolClientConfig update(ProtocolClientConfig config, ProtocolClientConfigDraft draft) {
        ProtocolClientConfigEntity entity = findEntity(config.clientId(), config.protocol());
        if (entity == null) {
            throw new ConflictException(
                    ProtocolErrorCodes.CLIENT_CONFIG_NOT_FOUND,
                    "protocol config disappeared for client " + config.clientId() + " and " + config.protocol());
        }
        applyDraft(entity, draft);
        if (configs.updateById(entity) != 1) {
            throw new ConflictException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG,
                    "protocol config was modified concurrently for client " + config.clientId());
        }
        return toConfig(entity);
    }

    private ProtocolClientConfigEntity findEntity(long clientId, ProtocolType protocol) {
        return configs.selectOne(Wrappers.<ProtocolClientConfigEntity>lambdaQuery()
                .eq(ProtocolClientConfigEntity::getClientId, clientId)
                .eq(ProtocolClientConfigEntity::getProtocol, protocol.databaseValue()));
    }

    private static void applyDraft(ProtocolClientConfigEntity entity, ProtocolClientConfigDraft draft) {
        entity.setEntityId(draft.entityId());
        entity.setAcsUrl(draft.acsUrl());
        entity.setSloUrl(draft.sloUrl());
        entity.setMetadataXml(draft.metadataXml());
        entity.setAttributes(draft.attributes());
    }

    private static ConflictException configTaken(long clientId, ProtocolType protocol) {
        return new ConflictException(
                ProtocolErrorCodes.INVALID_CLIENT_CONFIG,
                "protocol config already exists for client " + clientId + " and " + protocol.databaseValue());
    }

    private static boolean isUniqueViolation(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static ProtocolClientConfig toConfig(ProtocolClientConfigEntity entity) {
        return new ProtocolClientConfig(
                entity.getId(),
                entity.getClientId(),
                ProtocolType.fromDatabase(entity.getProtocol()),
                entity.getEntityId(),
                entity.getAcsUrl(),
                entity.getSloUrl(),
                entity.getMetadataXml(),
                entity.getAttributes() == null ? Map.of() : entity.getAttributes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}