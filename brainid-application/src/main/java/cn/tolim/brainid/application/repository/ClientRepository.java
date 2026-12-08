package cn.tolim.brainid.application.repository;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;

public interface ClientRepository {

    Optional<Client> findById(long id);

    Optional<Client> findByClientId(String clientId);

    List<Client> findActive();

    Client create(NewClient client);

    Optional<ClientConsent> findConsent(long clientId, String subjectId);

    ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes);

    void revokeConsent(long clientId, String subjectId);
}