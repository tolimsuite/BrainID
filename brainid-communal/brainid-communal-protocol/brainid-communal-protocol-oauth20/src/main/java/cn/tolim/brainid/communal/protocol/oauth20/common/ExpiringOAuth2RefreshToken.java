package cn.tolim.brainid.communal.protocol.oauth20.common;

import java.util.Date;

public interface ExpiringOAuth2RefreshToken extends OAuth2RefreshToken {

    Date getExpiration();

}
