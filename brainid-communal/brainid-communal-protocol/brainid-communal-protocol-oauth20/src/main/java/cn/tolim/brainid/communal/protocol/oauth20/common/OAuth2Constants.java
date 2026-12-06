package cn.tolim.brainid.communal.protocol.oauth20.common;

import cn.tolim.brainid.communal.core.api.ApiVersion;

public class OAuth2Constants {

    public static final class PARAMETER {
        public static final String CLIENT_ID = "client_id";

        public static final String CLIENT_SECRET = "client_secret";

        public static final String STATE = "state";

        public static final String SCOPE = "scope";

        public static final String CODE = "code";

        public static final String TOKEN = "token";

        public static final String TOKEN_TYPE = "token_type";

        public static final String EXPIRES_IN = "expires_in";

        public static final String REDIRECT_URI = "redirect_uri";

        public static final String RESPONSE_TYPE = "response_type";

        public static final String USER_OAUTH_APPROVAL = "user_oauth_approval";

        public static final String SCOPE_PREFIX = "scope.";

        public static final String GRANT_TYPE = "grant_type";
        public static final String GRANT_TYPE_CODE = "code";
        public static final String GRANT_TYPE_PASSWORD = "password";
        public static final String GRANT_TYPE_IMPLICIT = "implicit";
        public static final String GRANT_TYPE_AUTHORIZATION_CODE = "authorization_code";
        public static final String GRANT_TYPE_CLIENT_CREDENTIALS = "client_credentials";
        public static final String GRANT_TYPE_REFRESH_TOKEN = "refresh_token";

        public static final String GRANT_TYPE_DEVICE_CODE = "urn:ietf:params:oauth:grant-type:device_code";

        public static final String GRANT_TYPE_TOKEN_EXCHANGE = "urn:ietf:params:oauth:grant-type:token-exchange";

        public static final String GRANT_TYPE_CIBA = "urn:openid:params:grant-type:ciba";

        public static final String GRANT_TYPE_JWT_BEARER = "urn:ietf:params:oauth:grant-type:jwt-bearer";

        public static final String ASSERTION = "assertion";

        public static final String CLIENT_ASSERTION = "client_assertion";

        public static final String CLIENT_ASSERTION_TYPE = "client_assertion_type";

        public static final String CLIENT_ASSERTION_TYPE_JWT_BEARER =
                "urn:ietf:params:oauth:client-assertion-type:jwt-bearer";

        public static final String TOKEN_TYPE_ACCESS_TOKEN = "urn:ietf:params:oauth:token-type:access_token";

        public static final String DEVICE_CODE = "device_code";

        public static final String USER_CODE = "user_code";

        public static final String VERIFICATION_URI = "verification_uri";

        public static final String VERIFICATION_URI_COMPLETE = "verification_uri_complete";

        public static final String INTERVAL = "interval";

        public static final String SUBJECT_TOKEN = "subject_token";

        public static final String SUBJECT_TOKEN_TYPE = "subject_token_type";

        public static final String REQUESTED_TOKEN_TYPE = "requested_token_type";

        public static final String ISSUED_TOKEN_TYPE = "issued_token_type";

        public static final String AUDIENCE = "audience";

        public static final String LOGIN_HINT = "login_hint";

        public static final String BINDING_MESSAGE = "binding_message";

        public static final String AUTH_REQ_ID = "auth_req_id";

        public static final String REQUEST_URI = "request_uri";

        public static final String REQUEST = "request";

        public static final String REQUEST_URI_PREFIX = "urn:ietf:params:oauth:request_uri:";

        public static final String ACCESS_TOKEN = "access_token";

        public static final String APPROVAL_PROMPT = "approval_prompt";

        public static final String CODE_CHALLENGE = "code_challenge";

        public static final String CODE_CHALLENGE_METHOD = "code_challenge_method";

        public static final String CODE_VERIFIER = "code_verifier";

    }

    public static class PKCE_TYPE {
        public static final String PKCE_TYPE_YES = "YES";
        public static final String PKCE_TYPE_NO = "NO";
    }

    public static class CODE_CHALLENGE_METHOD_TYPE {
        public static final String PLAIN = "plain";
        public static final String S256 = "S256";
    }

    public static class ENDPOINT {

        public static final String ENDPOINT_BASE = ApiVersion.PREFIX + "/authz/oauth/v20";

        public static final String ENDPOINT_AUTHORIZE = ENDPOINT_BASE + "/authorize";

        public static final String ENDPOINT_TOKEN = ENDPOINT_BASE + "/token";

        public static final String ENDPOINT_CHECK_TOKEN = ENDPOINT_BASE + "/check_token";

        public static final String ENDPOINT_TOKEN_KEY = ENDPOINT_BASE + "/token_key";

        public static final String ENDPOINT_APPROVAL_CONFIRM = ENDPOINT_BASE + "/approval_confirm";

        public static final String ENDPOINT_ERROR = ENDPOINT_BASE + "/error";

        public static final String ENDPOINT_USERINFO = ApiVersion.PREFIX + "/oauth/v20/me";

        public static final String ENDPOINT_OPENID_CONNECT_USERINFO = ApiVersion.PREFIX + "/connect/v10/userinfo";

        public static final String ENDPOINT_TENCENT_IOA_AUTHORIZE = ApiVersion.PREFIX + "/oauth2/authorize";
        public static final String ENDPOINT_TENCENT_IOA_TOKEN = ApiVersion.PREFIX + "/oauth2/token";

        public static final String ENDPOINT_DEVICE_AUTHORIZATION = ENDPOINT_BASE + "/device_authorization";

        public static final String ENDPOINT_BACKCHANNEL_AUTHENTICATION = ENDPOINT_BASE + "/backchannel_authentication";

        public static final String ENDPOINT_PAR = ENDPOINT_BASE + "/par";

        public static final String ENDPOINT_REGISTER = ENDPOINT_BASE + "/register";

    }

    public static class DPOP {
        public static final String HEADER = "DPoP";

        public static final String PROOF_TYPE = "dpop+jwt";

        public static final String CLAIM_THUMBPRINT = "jkt";

        public static final String CLAIM_CONFIRMATION = "cnf";

        public static final long PROOF_LIFETIME_SECONDS = 300;

        public static final int REPLAY_MARKER_SECONDS = 600;

        public static final String REPLAY_KEY_PREFIX = "brainid:oauth:dpop:";
    }
}
