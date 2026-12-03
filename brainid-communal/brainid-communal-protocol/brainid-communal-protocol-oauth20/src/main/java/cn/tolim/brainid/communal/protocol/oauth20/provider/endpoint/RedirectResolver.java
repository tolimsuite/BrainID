package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;

public interface RedirectResolver {

    String resolveRedirect(String requestedRedirect, ClientDetails client) throws OAuth2Exception;

}
