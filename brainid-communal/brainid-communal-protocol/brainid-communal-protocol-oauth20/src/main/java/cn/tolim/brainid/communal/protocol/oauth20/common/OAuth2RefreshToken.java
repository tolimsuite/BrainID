package cn.tolim.brainid.communal.protocol.oauth20.common;

import com.fasterxml.jackson.annotation.JsonValue;

import java.io.Serializable;

public interface OAuth2RefreshToken extends Serializable {

    @JsonValue
    String getValue();

}
