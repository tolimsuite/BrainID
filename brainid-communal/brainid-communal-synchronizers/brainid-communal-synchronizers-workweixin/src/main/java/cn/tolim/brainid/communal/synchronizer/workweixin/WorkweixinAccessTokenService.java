package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.synchronizer.core.entity.AccessToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WorkweixinAccessTokenService {
    static final Logger _logger = LoggerFactory.getLogger(WorkweixinAccessTokenService.class);
    public static final String DEFAULT_TOKEN_URL =
            "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=%s&corpsecret=%s";
    String corpid;
    String corpsecret;
    String tokenUrl = DEFAULT_TOKEN_URL;

    public WorkweixinAccessTokenService() {
    }

    public WorkweixinAccessTokenService(String corpid, String corpsecret) {
        this(corpid, corpsecret, DEFAULT_TOKEN_URL);
    }

    public WorkweixinAccessTokenService(String corpid, String corpsecret, String tokenUrl) {
        super();
        this.corpid = corpid;
        this.corpsecret = corpsecret;
        this.tokenUrl = tokenUrl;
    }

    public static void main(String[] args) {

    }

    public String requestToken() {
        HttpRequestAdapter request = new HttpRequestAdapter();
        String responseBody = request.get(String.format(tokenUrl, corpid, corpsecret));

        AccessToken accessToken = JsonUtils.stringToObject(responseBody, AccessToken.class);
        if (accessToken == null) {
            _logger.warn("Workweixin access token response could not be parsed");
            return "";
        }
        _logger.debug("Workweixin access token response errcode {}", accessToken.getErrcode());
        if (accessToken.getErrcode() == 0) {
            return accessToken.getAccess_token();
        }
        _logger.warn("Workweixin access token request failed with errcode {} and errmsg {}",
                accessToken.getErrcode(), accessToken.getErrmsg());
        return "";
    }

    public String getCorpid() {
        return corpid;
    }

    public void setCorpid(String corpid) {
        this.corpid = corpid;
    }

    public String getCorpsecret() {
        return corpsecret;
    }

    public void setCorpsecret(String corpsecret) {
        this.corpsecret = corpsecret;
    }

    public String getTokenUrl() {
        return tokenUrl;
    }

    public void setTokenUrl(String tokenUrl) {
        this.tokenUrl = tokenUrl;
    }

}
