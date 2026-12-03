package cn.tolim.brainid.communal.protocol.extend.adapter;

import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.http.HttpsTrusts;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.app.entity.ExtraAttrs;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.time.Instant;
import java.util.HashMap;

public class CndnsApiMailAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(CndnsApiMailAdapter.class);
    static String SIGN_STRING = "action=getDomainInfo&appid=%s%s";
    static String SIGN_EMAIL_STRING = "action=getUserInfo&appid=%s&email=%s&time=%s%s";
    static String ADMIN_AUTHKEY_URI = "https://www.cndnsapi.com/email/clientmanagement?action=getDomailUrl&appid=%s&sign=%s&time=%s";
    static String AUTHKEY_URI = "https://www.cndnsapi.com/email/clientmanagement?action=getWebMailUrl&appid=%s&sign=%s&time=%s";
    @Override
    public Object generateInfo() {
        return null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        HttpsTrusts.beforeConnection();

        Apps details = (Apps) app;
        ExtraAttrs extraAttrs = null;
        String action = "getWebMailUrl";
        String domain = null;
        if (details.getIsExtendAttr() == 1) {
            extraAttrs = new ExtraAttrs(details.getExtendAttr());
            if (extraAttrs.get("action") == null || "getWebMailUrl".equalsIgnoreCase(extraAttrs.get("action"))) {
                action = "getWebMailUrl";
            } else if ("getDomailUrl".equalsIgnoreCase(extraAttrs.get("action"))) {
                action = "getDomailUrl";
                domain = extraAttrs.get("domain");
            }
        }

        String timestamp = "" + Instant.now().getEpochSecond();

        String tokenDigest = DigestUtils.sha256Hex(details.getCredentials());
        HashMap<String, Object> requestParamenter = new HashMap<String, Object>();
        String redirect_uri = "";
        if ("getDomailUrl".equalsIgnoreCase(action)) {
            String sign = DigestUtils.sha256Hex
                    (String.format(
                            SIGN_STRING,
                            details.getPrincipal(), timestamp, tokenDigest));
            requestParamenter.put("domain", domain);
            String responseBody = new HttpRequestAdapter().post(
                    String.format(ADMIN_AUTHKEY_URI, details.getPrincipal(), sign, timestamp), requestParamenter);

            HashMap<String, String> authKey = JsonUtils.stringToObject(responseBody, HashMap.class);
            redirect_uri = authKey.get("adminUrl");

        } else {
            String sign = DigestUtils.sha256Hex
                    (String.format(
                            SIGN_EMAIL_STRING,
                            details.getPrincipal(), userInfo.getEmail(), timestamp, tokenDigest));
            requestParamenter.put("email", userInfo.getWorkEmail());
            String responseBody = new HttpRequestAdapter().post(
                    String.format(AUTHKEY_URI, details.getPrincipal(), sign, timestamp), requestParamenter);

            HashMap<String, String> authKey = JsonUtils.stringToObject(responseBody, HashMap.class);
            redirect_uri = authKey.get("webmailUrl");
        }

        _logger.debug("redirect_uri : " + redirect_uri);

        modelAndView.addObject("redirect_uri", redirect_uri);

        return modelAndView;
    }

}
