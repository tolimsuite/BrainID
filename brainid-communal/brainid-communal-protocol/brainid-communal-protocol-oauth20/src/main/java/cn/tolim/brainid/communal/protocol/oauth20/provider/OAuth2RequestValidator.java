package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidScopeException;

public interface OAuth2RequestValidator {

    public void validateScope(AuthorizationRequest authorizationRequest, ClientDetails client) throws InvalidScopeException;

    public void validateScope(TokenRequest tokenRequest, ClientDetails client) throws InvalidScopeException;

}
