package cn.tolim.brainid.communal.core.config;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Component
@Configuration
public class AuthJwkConfig {
    @Value("${brainid.auth.jwt.expires:28800}")
    int expires;

    @Value("${brainid.auth.jwt.secret}")
    String secret;

    @Value("${brainid.auth.jwt.refresh.expires:86400}")
    int refreshExpires;

    @Value("${brainid.auth.jwt.refresh.secret}")
    String refreshSecret;

    @Value("${brainid.auth.jwt.issuer:https://oauth.tolim.cn/}")
    String issuer;

    public AuthJwkConfig() {
        super();
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }


    public int getExpires() {
        return expires;
    }

    public void setExpires(int expires) {
        this.expires = expires;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public int getRefreshExpires() {
        return refreshExpires;
    }

    public void setRefreshExpires(int refreshExpires) {
        this.refreshExpires = refreshExpires;
    }

    public String getRefreshSecret() {
        return refreshSecret;
    }

    public void setRefreshSecret(String refreshSecret) {
        this.refreshSecret = refreshSecret;
    }

    public void checkProductionEnvironmentSecret() {
        if (StringUtils.length(secret) < 32) {
            throw new IllegalStateException(
                    "brainid.auth.jwt.secret must be configured with at least 32 characters");
        }
        if (StringUtils.length(refreshSecret) < 32) {
            throw new IllegalStateException(
                    "brainid.auth.jwt.refresh.secret must be configured with at least 32 characters");
        }
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("AuthJwkConfig [issuer=");
        builder.append(issuer);
        builder.append(", expires=");
        builder.append(expires);
        builder.append("]");
        return builder.toString();
    }

}
