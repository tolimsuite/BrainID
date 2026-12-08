package cn.tolim.brainid.synchronizer.dingtalk.client;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkApiException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkDirectoryException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkResponseException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTransportException;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkDepartment;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkAccessToken;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkTokenSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public final class TopDingTalkDirectoryClient implements DingTalkDirectoryClient {

    private static final String DEPARTMENT_LIST_PATH = "/topapi/v2/department/listsub";
    private static final String USER_LIST_PATH = "/topapi/v2/user/list";
    private static final Set<Integer> TOKEN_ERROR_CODES = Set.of(40014, 42001);
    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_OK = 200;

    private final DingTalkTopTransport transport;
    private final DingTalkTokenSource tokenSource;
    private final String baseUrl;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public TopDingTalkDirectoryClient(
            DingTalkTopTransport transport, DingTalkTokenSource tokenSource, String baseUrl) {
        this.transport = transport;
        this.tokenSource = tokenSource;
        this.baseUrl = baseUrl;
    }

    @Override
    public List<DingTalkDepartment> listSubDepartments(long departmentId) {
        ObjectNode body = jsonMapper.createObjectNode();
        body.put("dept_id", departmentId);
        JsonNode result = result(DEPARTMENT_LIST_PATH, execute(DEPARTMENT_LIST_PATH, body));
        if (!result.isArray()) {
            throw new DingTalkResponseException("dingtalk top endpoint " + DEPARTMENT_LIST_PATH
                    + " returned a result that is not an array");
        }
        List<DingTalkDepartment> departments = new ArrayList<>(result.size());
        for (JsonNode department : result) {
            if (!department.isObject()) {
                throw new DingTalkResponseException("dingtalk top endpoint " + DEPARTMENT_LIST_PATH
                        + " returned a department that is not an object");
            }
            departments.add(new DingTalkDepartment(
                    requiredLong(department, "dept_id", DEPARTMENT_LIST_PATH)));
        }
        return List.copyOf(departments);
    }

    @Override
    public DingTalkUserPage listDepartmentUsers(DingTalkUserQuery query) {
        ObjectNode body = jsonMapper.createObjectNode();
        body.put("dept_id", query.departmentId());
        body.put("cursor", query.cursor());
        body.put("size", query.size());
        body.put("language", query.language());
        body.put("order_field", query.orderField());
        JsonNode result = result(USER_LIST_PATH, execute(USER_LIST_PATH, body));
        if (!result.isObject()) {
            throw new DingTalkResponseException("dingtalk top endpoint " + USER_LIST_PATH
                    + " returned a result that is not an object");
        }
        JsonNode list = result.get("list");
        if (list == null || !list.isArray()) {
            throw new DingTalkResponseException("dingtalk top endpoint " + USER_LIST_PATH
                    + " response is missing the user list");
        }
        boolean hasMore = requiredBoolean(result, "has_more", USER_LIST_PATH);
        long nextCursor = hasMore ? requiredLong(result, "next_cursor", USER_LIST_PATH) : 0L;
        List<DingTalkTopUser> users = new ArrayList<>(list.size());
        for (JsonNode user : list) {
            if (!user.isObject()) {
                throw new DingTalkResponseException("dingtalk top endpoint " + USER_LIST_PATH
                        + " returned a user that is not an object");
            }
            users.add(new DingTalkTopUser(
                    optionalText(user, "userid", USER_LIST_PATH),
                    optionalText(user, "unionid", USER_LIST_PATH),
                    optionalText(user, "name", USER_LIST_PATH),
                    optionalText(user, "email", USER_LIST_PATH),
                    optionalText(user, "mobile", USER_LIST_PATH),
                    optionalBoolean(user, "active", USER_LIST_PATH)));
        }
        return new DingTalkUserPage(users, hasMore, nextCursor);
    }

    private JsonNode execute(String path, ObjectNode body) {
        DingTalkAccessToken token = tokenSource.token();
        try {
            return executeOnce(path, body, token);
        } catch (TokenRejection rejection) {
            tokenSource.invalidate(token);
            DingTalkAccessToken refreshed = tokenSource.token();
            try {
                return executeOnce(path, body, refreshed);
            } catch (TokenRejection retried) {
                tokenSource.invalidate(refreshed);
                throw rejectionFailure(path, retried);
            }
        }
    }

    private JsonNode executeOnce(String path, ObjectNode body, DingTalkAccessToken token) {
        DingTalkTopHttpResponse response =
                transport.post(url(path, token.value()), jsonMapper.writeValueAsString(body));
        if (response.statusCode() == HTTP_UNAUTHORIZED) {
            throw TokenRejection.unauthorized();
        }
        if (response.statusCode() != HTTP_OK) {
            throw new DingTalkTransportException("dingtalk top endpoint " + path
                    + " failed with HTTP status " + response.statusCode());
        }
        JsonNode root = parse(path, response.body());
        int errcode = requiredInt(root, "errcode", path + " response");
        if (errcode == 0) {
            return root;
        }
        String errmsg = optionalText(root, "errmsg", path + " response");
        if (TOKEN_ERROR_CODES.contains(errcode)) {
            throw TokenRejection.rejected(errcode, errmsg);
        }
        throw new DingTalkApiException(errcode, errmsg, false);
    }

    private String url(String path, String accessToken) {
        return baseUrl + path + "?access_token="
                + URLEncoder.encode(accessToken, StandardCharsets.UTF_8);
    }

    private JsonNode parse(String path, String body) {
        try {
            return jsonMapper.readTree(body);
        } catch (JacksonException e) {
            throw new DingTalkResponseException("dingtalk top endpoint " + path
                    + " returned an unreadable response body", e);
        }
    }

    private static DingTalkDirectoryException rejectionFailure(String path, TokenRejection rejection) {
        if (rejection.errcode == null) {
            return new DingTalkTokenException("dingtalk top endpoint " + path
                    + " rejected the access token with HTTP status " + HTTP_UNAUTHORIZED);
        }
        return new DingTalkApiException(rejection.errcode, rejection.errmsg, true);
    }

    private static JsonNode result(String path, JsonNode root) {
        JsonNode result = root.get("result");
        if (result == null || result.isNull()) {
            throw new DingTalkResponseException("dingtalk top endpoint " + path
                    + " response is missing result");
        }
        return result;
    }

    private static int requiredInt(JsonNode node, String field, String context) {
        JsonNode value = required(node, field, context);
        if (value.isIntegralNumber()) {
            return value.intValue();
        }
        if (value.isString()) {
            try {
                return Integer.parseInt(value.stringValue().strip());
            } catch (NumberFormatException e) {
                throw new DingTalkResponseException(context + " field " + field
                        + " is not an integer", e);
            }
        }
        throw new DingTalkResponseException(context + " field " + field + " is not an integer");
    }

    private static long requiredLong(JsonNode node, String field, String context) {
        JsonNode value = required(node, field, context);
        if (value.isIntegralNumber()) {
            return value.longValue();
        }
        if (value.isString()) {
            try {
                return Long.parseLong(value.stringValue().strip());
            } catch (NumberFormatException e) {
                throw new DingTalkResponseException(context + " field " + field
                        + " is not an integer", e);
            }
        }
        throw new DingTalkResponseException(context + " field " + field + " is not an integer");
    }

    private static boolean requiredBoolean(JsonNode node, String field, String context) {
        Boolean value = optionalBoolean(node, field, context);
        if (value == null) {
            throw new DingTalkResponseException(context + " is missing " + field);
        }
        return value;
    }

    private static Boolean optionalBoolean(JsonNode node, String field, String context) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isBoolean()) {
            return value.booleanValue();
        }
        if (value.isString()) {
            String text = value.stringValue().strip();
            if ("true".equalsIgnoreCase(text)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(text)) {
                return Boolean.FALSE;
            }
        }
        throw new DingTalkResponseException(context + " field " + field + " is not a boolean");
    }

    private static String optionalText(JsonNode node, String field, String context) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isString()) {
            throw new DingTalkResponseException(context + " field " + field + " is not text");
        }
        return value.stringValue();
    }

    private static JsonNode required(JsonNode node, String field, String context) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new DingTalkResponseException(context + " is missing " + field);
        }
        return value;
    }

    private static final class TokenRejection extends RuntimeException {

        private final Integer errcode;
        private final String errmsg;

        private TokenRejection(Integer errcode, String errmsg) {
            this.errcode = errcode;
            this.errmsg = errmsg;
        }

        private static TokenRejection unauthorized() {
            return new TokenRejection(null, null);
        }

        private static TokenRejection rejected(int errcode, String errmsg) {
            return new TokenRejection(errcode, errmsg);
        }
    }
}