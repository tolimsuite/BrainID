package cn.tolim.brainid.communal.protocol.oauth20.common;

import java.util.Date;

public class DefaultExpiringOAuth2RefreshToken extends DefaultOAuth2RefreshToken implements ExpiringOAuth2RefreshToken {

    private static final long serialVersionUID = 3449554332764129719L;

    private final Date expiration;

    public DefaultExpiringOAuth2RefreshToken(String value, Date expiration) {
        super(value);
        this.expiration = expiration;
    }

    @Override
    public Date getExpiration() {
        return expiration;
    }

}
