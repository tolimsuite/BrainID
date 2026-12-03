package cn.tolim.brainid.communal.synchronizer.dingtalk;

import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.request.OapiGettokenRequest;
import com.dingtalk.api.response.OapiGettokenResponse;
import com.taobao.api.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DingtalkAccessTokenService {
    static final Logger _logger = LoggerFactory.getLogger(DingtalkAccessTokenService.class);
    public static final String DEFAULT_TOKEN_URL = "https://oapi.dingtalk.com/gettoken";

    String appkey;

    String appsecret;

    String tokenUrl = DEFAULT_TOKEN_URL;

    public DingtalkAccessTokenService() {

    }

    public DingtalkAccessTokenService(String appkey, String appsecret) {
        this(appkey, appsecret, DEFAULT_TOKEN_URL);
    }

    public DingtalkAccessTokenService(String appkey, String appsecret, String tokenUrl) {
        super();
        this.appkey = appkey;
        this.appsecret = appsecret;
        this.tokenUrl = tokenUrl;
    }

    public static void main(String[] args) {

    }

    public String requestToken() throws ApiException {
        DefaultDingTalkClient client = new DefaultDingTalkClient(tokenUrl);
        client.setNeedEnableLogger(false);
        OapiGettokenRequest request = new OapiGettokenRequest();
        request.setAppkey(appkey);
        request.setAppsecret(appsecret);
        request.setHttpMethod("GET");
        OapiGettokenResponse response = client.execute(request);
        _logger.debug("Dingtalk access token response errcode {}", response.getErrcode());

        if (response.getErrcode() == 0) {
            return response.getAccessToken();
        }
        _logger.warn("Dingtalk access token request failed with errcode {} and errmsg {}",
                response.getErrcode(), response.getErrmsg());
        return "";
    }

    public String getAppkey() {
        return appkey;
    }

    public void setAppkey(String appkey) {
        this.appkey = appkey;
    }

    public String getAppsecret() {
        return appsecret;
    }

    public void setAppsecret(String appsecret) {
        this.appsecret = appsecret;
    }

    public String getTokenUrl() {
        return tokenUrl;
    }

    public void setTokenUrl(String tokenUrl) {
        this.tokenUrl = tokenUrl;
    }

}
