package cn.tolim.brainid.communal.authentication.social.oauth.model;

import org.apache.commons.lang3.StringUtils;

import java.io.Serial;
import java.io.Serializable;

public class AuthCallback implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String code;
    private String auth_code;
    private String state;
    private String authorization_code;
    private String oauth_token;
    private String oauth_verifier;
    private String user;
    private String error;

    public AuthCallback() {
    }

    public AuthCallback(String code, String auth_code, String state, String authorization_code,
                        String oauth_token, String oauth_verifier, String user, String error) {
        this.code = code;
        this.auth_code = auth_code;
        this.state = state;
        this.authorization_code = authorization_code;
        this.oauth_token = oauth_token;
        this.oauth_verifier = oauth_verifier;
        this.user = user;
        this.error = error;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getCode() {
        return StringUtils.isEmpty(code) ? auth_code : code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getAuth_code() {
        return auth_code;
    }

    public void setAuth_code(String auth_code) {
        this.auth_code = auth_code;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getAuthorization_code() {
        return authorization_code;
    }

    public void setAuthorization_code(String authorization_code) {
        this.authorization_code = authorization_code;
    }

    public String getOauth_token() {
        return oauth_token;
    }

    public void setOauth_token(String oauth_token) {
        this.oauth_token = oauth_token;
    }

    public String getOauth_verifier() {
        return oauth_verifier;
    }

    public void setOauth_verifier(String oauth_verifier) {
        this.oauth_verifier = oauth_verifier;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public static final class Builder {
        private String code;
        private String auth_code;
        private String state;
        private String authorization_code;
        private String oauth_token;
        private String oauth_verifier;
        private String user;
        private String error;

        private Builder() {
        }

        public Builder code(String code) {
            this.code = code;
            return this;
        }

        public Builder auth_code(String auth_code) {
            this.auth_code = auth_code;
            return this;
        }

        public Builder state(String state) {
            this.state = state;
            return this;
        }

        public Builder authorization_code(String authorization_code) {
            this.authorization_code = authorization_code;
            return this;
        }

        public Builder oauth_token(String oauth_token) {
            this.oauth_token = oauth_token;
            return this;
        }

        public Builder oauth_verifier(String oauth_verifier) {
            this.oauth_verifier = oauth_verifier;
            return this;
        }

        public Builder user(String user) {
            this.user = user;
            return this;
        }

        public Builder error(String error) {
            this.error = error;
            return this;
        }

        public AuthCallback build() {
            return new AuthCallback(code, auth_code, state, authorization_code, oauth_token,
                    oauth_verifier, user, error);
        }
    }
}
