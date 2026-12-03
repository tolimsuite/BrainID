package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;

public interface ClientDetailsService {

    ClientDetails loadClientByClientId(String clientId, boolean cached) throws ClientRegistrationException;

}
