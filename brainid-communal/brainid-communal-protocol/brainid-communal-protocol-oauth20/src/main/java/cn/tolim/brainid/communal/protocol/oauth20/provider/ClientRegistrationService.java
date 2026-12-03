package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;

import java.util.List;

public interface ClientRegistrationService {

    void addClientDetails(ClientDetails clientDetails) throws ClientAlreadyExistsException;

    void updateClientDetails(ClientDetails clientDetails) throws NoSuchClientException;

    void updateClientSecret(String clientId, String secret) throws NoSuchClientException;

    void removeClientDetails(String clientId) throws NoSuchClientException;

    List<ClientDetails> listClientDetails();

}
