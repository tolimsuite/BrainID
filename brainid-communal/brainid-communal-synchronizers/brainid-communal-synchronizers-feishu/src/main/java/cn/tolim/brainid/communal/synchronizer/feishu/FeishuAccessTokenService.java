package cn.tolim.brainid.communal.synchronizer.feishu;

import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class FeishuAccessTokenService {
    static final Logger _logger = LoggerFactory.getLogger(FeishuAccessTokenService.class);
    public static final String DEFAULT_TOKEN_URL =
            "https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal";
    String appId;
    String appSecret;
    String tokenUrl = DEFAULT_TOKEN_URL;

    public FeishuAccessTokenService() {
    }

    public FeishuAccessTokenService(String appId, String appSecret) {
        this(appId, appSecret, DEFAULT_TOKEN_URL);
    }

    public FeishuAccessTokenService(String appId, String appSecret, String tokenUrl) {
        super();
        this.appId = appId;
        this.appSecret = appSecret;
        this.tokenUrl = tokenUrl;
    }

    public static void main(String[] args) {

    }

    public String requestToken() {
        HttpRequestAdapter request = new HttpRequestAdapter(ContentType.APPLICATION_JSON);
        Map<String, Object> parameterMap = new HashMap<String, Object>();
        parameterMap.put("app_id", appId);
        parameterMap.put("app_secret", appSecret);
        String responseBody = request.post(tokenUrl, parameterMap, null);

        FeishuTokenResponse accessToken = JsonUtils.stringToObject(responseBody, FeishuTokenResponse.class);
        if (accessToken == null) {
            _logger.warn("Feishu access token response could not be parsed");
            return "";
        }
        _logger.debug("Feishu access token response code {}", accessToken.getCode());
        if (accessToken.getCode() == 0) {
            return accessToken.getTenant_access_token();
        }
        _logger.warn("Feishu access token request failed with code {} and msg {}",
                accessToken.getCode(), accessToken.getMsg());
        return "";
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getTokenUrl() {
        return tokenUrl;
    }

    public void setTokenUrl(String tokenUrl) {
        this.tokenUrl = tokenUrl;
    }

    private static final class FeishuTokenResponse {

        private int code;
        private String msg;
        private String tenant_access_token;

        public int getCode() {
            return code;
        }

        public void setCode(int code) {
            this.code = code;
        }

        public String getMsg() {
            return msg;
        }

        public void setMsg(String msg) {
            this.msg = msg;
        }

        public String getTenant_access_token() {
            return tenant_access_token;
        }

        public void setTenant_access_token(String tenant_access_token) {
            this.tenant_access_token = tenant_access_token;
        }
    }

}
