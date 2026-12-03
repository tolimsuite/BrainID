package cn.tolim.brainid.communal.protocol.extend.adapter;

import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.app.entity.ExtraAttrs;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.time.Instant;

public class TimestampSignAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(TimestampSignAdapter.class);

    @Override
    public Object generateInfo() {
        return null;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        Apps details = (Apps) app;

        String code = details.getPrincipal();
        String key = details.getCredentials();
        String timestamp = "" + Instant.now().getEpochSecond();
        String token = DigestUtils.sha256Hex(code + key + timestamp);

        ExtraAttrs extraAttrs = null;
        if (details.getIsExtendAttr() == 1) {
            extraAttrs = new ExtraAttrs(details.getExtendAttr());
            String signature = extraAttrs.get("sign");
            if (signature == null || "sha256".equalsIgnoreCase(signature)) {
                token = DigestUtils.sha256Hex(code + key + timestamp);
            } else if ("sha384".equalsIgnoreCase(signature)) {
                token = DigestUtils.sha384Hex(code + key + timestamp);
            } else if ("sha512".equalsIgnoreCase(signature)) {
                token = DigestUtils.sha512Hex(code + key + timestamp);
            } else {
                throw new IllegalArgumentException(
                        "Unsupported extended API signature algorithm: " + signature);
            }
        }

        String account = userInfo.getUsername();

        String redirect_uri = String.format(details.getLoginUrl(), account, code, timestamp, token);

        _logger.debug("redirect_uri : " + redirect_uri);

        modelAndView.addObject("redirect_uri", redirect_uri);

        return modelAndView;

    }

}
