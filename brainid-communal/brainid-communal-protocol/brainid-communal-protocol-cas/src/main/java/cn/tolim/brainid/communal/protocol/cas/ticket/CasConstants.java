package cn.tolim.brainid.communal.protocol.cas.ticket;

import cn.tolim.brainid.communal.core.api.ApiVersion;

public class CasConstants {
    public static final class PARAMETER {
        public static final String ENDPOINT_CAS_DETAILS = "CAS_AUTHORIZE_ENDPOINT_CAS_DETAILS";

        public static final String PARAMETER_MAP = "CAS_AUTHORIZE_ENDPOINT_PARAMETER_MAP";

        public static final String TICKET = "ticket";

        public static final String SERVICE = "service";

        public static final String TARGET_SERVICE = "targetService";

        public static final String METHOD = "method";

        public static final String PROXY_CALLBACK_URL = "pgtUrl";

        public static final String RENEW = "renew";

        public static final String GATEWAY = "gateway";

        public static final String FORMAT = "format";

        public static final String PROXY_GRANTING_TICKET_ID = "pgtId";

        public static final String PROXY_GRANTING_TICKET = "pgt";

        public static final String PROXY_GRANTING_TICKET_IOU = "pgtIou";

        public static final String REST_USERNAME = "username";

        public static final String REST_PASSWORD = "password";
    }

    public static final class PREFIX {
        public static final String PROXY_TICKET_PREFIX = "PT";
        public static final String SERVICE_TICKET_PREFIX = "ST";
        public static final String PROXY_GRANTING_TICKET_PREFIX = "PGT";
        public static final String PROXY_GRANTING_TICKET_IOU_PREFIX = "PGTIOU";

        public static final String TICKET_GRANTING_TICKET_PREFIX = "TGT";
    }

    public static class ERROR_CODE {
        public static String INVALID_REQUEST = "INVALID_REQUEST";
        public static String INVALID_REQUEST_PROXY = "INVALID_REQUEST_PROXY";
        public static String INVALID_TICKET_SPEC = "INVALID_TICKET_SPEC";
        public static String INVALID_PROXY_CALLBACK = "INVALID_PROXY_CALLBACK";
        public static String INVALID_TICKET = "INVALID_TICKET";
        public static String INVALID_SERVICE = "INVALID_SERVICE";
        public static String INTERNAL_ERROR = "INTERNAL_ERROR";

        public static String UNAUTHORIZED_SERVICE_PROXY = "UNAUTHORIZED_SERVICE_PROXY";
        public static String UNAUTHORIZED_SERVICE = "UNAUTHORIZED_SERVICE";
    }

    public static class ENDPOINT {
        public static final String ENDPOINT_BASE = ApiVersion.PREFIX + "/authz/cas";
        public static final String ENDPOINT_LOGIN = ENDPOINT_BASE + "/login";

        public static final String ENDPOINT_LOGOUT = ENDPOINT_BASE + "/logout";

        public static final String ENDPOINT_PROXY_VALIDATE = ENDPOINT_BASE + "/proxyValidate";

        public static final String ENDPOINT_PROXY_VALIDATE_V3 = ENDPOINT_BASE + "/p3/proxyValidate";

        public static final String ENDPOINT_VALIDATE = ENDPOINT_BASE + "/validate";

        public static final String ENDPOINT_SERVICE_VALIDATE = ENDPOINT_BASE + "/serviceValidate";

        public static final String ENDPOINT_SERVICE_VALIDATE_V3 = ENDPOINT_BASE + "/p3/serviceValidate";

        public static final String ENDPOINT_PROXY = ENDPOINT_BASE + "/proxy";

        public static final String ENDPOINT_PROXY_V3 = ENDPOINT_BASE + "/p3/proxy";

        public static final String ENDPOINT_SERVICE_TICKET_GRANTING = ENDPOINT_BASE + "/granting";

        public static final String ENDPOINT_REST_TICKET_V1 = ENDPOINT_BASE + "/v1/tickets";

        public static final String ENDPOINT_REST_USERS_V1 = ENDPOINT_BASE + "/v1/users";

    }
}
