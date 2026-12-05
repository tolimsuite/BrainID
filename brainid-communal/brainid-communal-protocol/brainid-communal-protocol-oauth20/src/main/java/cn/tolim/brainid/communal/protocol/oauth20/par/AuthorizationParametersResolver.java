package cn.tolim.brainid.communal.protocol.oauth20.par;

import java.util.Map;

public interface AuthorizationParametersResolver {

    Map<String, String> resolve(Map<String, String> parameters);
}