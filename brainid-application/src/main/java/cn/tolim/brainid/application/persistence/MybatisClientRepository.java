package cn.tolim.brainid.application.persistence;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.error.ClientErrorCodes;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisClientRepository implements ClientRepository {

    private final ClientMapper clients;
    private final ConsentMapper consents;

    public MybatisClientRepository(ClientMapper clients, ConsentMapper consents) {
        this.clients = clients;
        this.consents = consents;
    }

    @Override
    public Optional<Client> findById(long id) {
        return Optional.ofNullable(clients.selectById(id)).map(MybatisClientRepository::toClient);
    }

    @Override
    public Optional<Client> findByClientId(String clientId) {
        ClientEntity entity = clients.selectOne(Wrappers.<ClientEntity>lambdaQuery()
                .eq(ClientEntity::getClientId, clientId));
        return Optional.ofNullable(entity).map(MybatisClientRepository::toClient);
    }

    @Override
    public List<Client> findActive() {
        return clients.selectList(Wrappers.<ClientEntity>lambdaQuery()
                        .eq(ClientEntity::getStatus, ClientStatus.ACTIVE.databaseValue()))
                .stream()
                .map(MybatisClientRepository::toClient)
                .toList();
    }

    @Override
    public Client create(NewClient client) {
        ClientEntity entity = new ClientEntity();
        entity.setClientId(client.clientId());
        entity.setClientSecretHash(client.clientSecretHash());
        entity.setName(client.name());
        entity.setRedirectUris(client.redirectUris());
        entity.setGrantTypes(client.grantTypes());
        entity.setScopes(client.scopes());
        entity.setAccessPaths(client.accessPaths());
        entity.setIpWhitelist(client.ipWhitelist());
        entity.setAccessTokenTtlSeconds(client.accessTokenTtlSeconds());
        entity.setRefreshTokenTtlSeconds(client.refreshTokenTtlSeconds());
        entity.setStatus(ClientStatus.ACTIVE.databaseValue());
        try {
            clients.insert(entity);
        } catch (DuplicateKeyException e) {
            throw clientIdTaken();
        } catch (PersistenceException e) {
            if (isUniqueViolation(e)) {
                throw clientIdTaken();
            }
            throw e;
        }
        return toClient(entity);
    }

    @Override
    public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
        return Optional.ofNullable(findConsentEntity(clientId, subjectId)).map(MybatisClientRepository::toConsent);
    }

    @Override
    public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
        requireClient(clientId);
        ConsentEntity existing = findConsentEntity(clientId, subjectId);
        if (existing == null) {
            ConsentEntity entity = new ConsentEntity();
            entity.setClientId(clientId);
            entity.setSubjectId(subjectId);
            entity.setScopes(scopes);
            entity.setGrantedAt(Instant.now());
            consents.insert(entity);
            return toConsent(entity);
        }
        existing.setScopes(scopes);
        existing.setGrantedAt(Instant.now());
        if (consents.updateById(existing) != 1) {
            throw new IllegalStateException(
                    "consent was modified concurrently: client " + clientId + " subject " + subjectId);
        }
        return toConsent(existing);
    }

    @Override
    public void revokeConsent(long clientId, String subjectId) {
        int deleted = consents.delete(Wrappers.<ConsentEntity>lambdaQuery()
                .eq(ConsentEntity::getClientId, clientId)
                .eq(ConsentEntity::getSubjectId, subjectId));
        if (deleted == 0) {
            throw new NotFoundException(
                    ClientErrorCodes.CONSENT_NOT_FOUND,
                    "consent not found for client " + clientId + " and subject " + subjectId);
        }
    }

    private ConsentEntity findConsentEntity(long clientId, String subjectId) {
        return consents.selectOne(Wrappers.<ConsentEntity>lambdaQuery()
                .eq(ConsentEntity::getClientId, clientId)
                .eq(ConsentEntity::getSubjectId, subjectId));
    }

    private void requireClient(long clientId) {
        if (clients.selectById(clientId) == null) {
            throw new NotFoundException(ClientErrorCodes.CLIENT_NOT_FOUND, "client not found: " + clientId);
        }
    }

    private static ConflictException clientIdTaken() {
        return new ConflictException(ClientErrorCodes.CLIENT_ID_TAKEN, "client id is already taken");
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

    private static Client toClient(ClientEntity entity) {
        return new Client(
                entity.getId(),
                entity.getClientId(),
                entity.getClientSecretHash(),
                entity.getName(),
                entity.getRedirectUris(),
                entity.getGrantTypes(),
                entity.getScopes(),
                entity.getAccessPaths() == null ? List.of() : entity.getAccessPaths(),
                entity.getIpWhitelist() == null ? List.of() : entity.getIpWhitelist(),
                entity.getAccessTokenTtlSeconds(),
                entity.getRefreshTokenTtlSeconds(),
                ClientStatus.fromDatabase(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }

    private static ClientConsent toConsent(ConsentEntity entity) {
        return new ClientConsent(
                entity.getId(),
                entity.getClientId(),
                entity.getSubjectId(),
                entity.getScopes(),
                entity.getGrantedAt(),
                entity.getVersion());
    }
}