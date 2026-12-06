package cn.tolim.brainid.communal.protocol.extend.adapter;

import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.app.entity.ExtraAttrs;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.time.Instant;

public class ZentaoAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(ZentaoAdapter.class);
    static String login_url_template = "api.php?m=user&f=apilogin&account=%s&code=%s&time=%s&token=%s";
    static String login_url_m_template = "account=%s&code=%s&time=%s&token=%s";

    @Override
    public Object generateInfo() {
        return null;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        Apps details = (Apps) app;
        ExtraAttrs extraAttrs = null;
        if (details.getIsExtendAttr() == 1) {
            extraAttrs = new ExtraAttrs(details.getExtendAttr());
        }
        _logger.trace("Extra Attrs " + extraAttrs);
        String code = details.getPrincipal();
        String key = details.getCredentials();
        String time = "" + Instant.now().getEpochSecond();

        String token = DigestUtils.sha256Hex(code + key + time);

        String account = userInfo.getUsername();

        String redirect_uri = details.getLoginUrl();
        if (redirect_uri.indexOf("api.php?") < 0) {
            if (redirect_uri.endsWith("/")) {
                redirect_uri += String.format(login_url_template, account, code, time, token);
            } else {
                redirect_uri += "/" + String.format(login_url_template, account, code, time, token);
            }
        } else if (redirect_uri.endsWith("&")) {
            redirect_uri += String.format(login_url_m_template, account, code, time, token);
        } else {
            redirect_uri += "&" + String.format(login_url_m_template, account, code, time, token);
        }

        _logger.debug("redirect_uri : " + redirect_uri);
        modelAndView = new ModelAndView("authorize/redirect_oauth_submit");
        modelAndView.addObject("redirect_uri", redirect_uri);

        return modelAndView;
    }

}
