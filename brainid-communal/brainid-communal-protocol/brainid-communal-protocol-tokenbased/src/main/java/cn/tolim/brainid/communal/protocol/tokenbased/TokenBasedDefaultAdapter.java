package cn.tolim.brainid.communal.protocol.tokenbased;

import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.util.Date;
import java.util.HashMap;

public class TokenBasedDefaultAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(TokenBasedDefaultAdapter.class);
    String token = "";

    @Override
    public Object generateInfo() {
        AppsTokenBasedDetails details = (AppsTokenBasedDetails) app;
        HashMap<String, String> beanMap = new HashMap<String, String>();

        beanMap.put("randomId", (new StringGenerator()).uuidGenerate());
        if (details.getUserPropertys() != null && !"".equals(details.getUserPropertys())) {

            if (details.getUserPropertys().indexOf("userId") > -1) {
                beanMap.put("userId", userInfo.getId());
            }

            if (details.getUserPropertys().indexOf("username") > -1) {
                beanMap.put("username", userInfo.getUsername());
            }

            if (details.getUserPropertys().indexOf("email") > -1) {
                beanMap.put("email", userInfo.getEmail());
            }

            if (details.getUserPropertys().indexOf("windowsAccount") > -1) {
                beanMap.put("windowsAccount", userInfo.getWindowsAccount());
            }

            if (details.getUserPropertys().indexOf("employeeNumber") > -1) {
                beanMap.put("employeeNumber", userInfo.getEmployeeNumber());
            }

            if (details.getUserPropertys().indexOf("department") > -1) {
                beanMap.put("department", userInfo.getDepartment());
            }

            if (details.getUserPropertys().indexOf("departmentId") > -1) {
                beanMap.put("departmentId", userInfo.getDepartmentId());
            }
        }

        beanMap.put("displayName", userInfo.getDisplayName());
        beanMap.put(WebConstants.ONLINE_TICKET_NAME, principal.getSessionId());

        DateTime currentDateTime = DateTime.now();
        Date expirationTime = currentDateTime.plusSeconds(details.getExpires()).toDate();
        String expiresString = DateUtils.toUtc(expirationTime);
        _logger.debug("UTC Local current date : " + DateUtils.toUtcLocal(currentDateTime.toDate()));
        _logger.debug("UTC  current Date : " + DateUtils.toUtc(currentDateTime));
        _logger.debug("UTC  expires Date : " + DateUtils.toUtc(currentDateTime));

        beanMap.put("at", DateUtils.toUtc(currentDateTime));

        beanMap.put("expires", expiresString);

        token = JsonUtils.toString(beanMap);

        return token;
    }

    @Override
    public Object encrypt(Object data, String algorithmKey, String algorithm) {
        token = super.encrypt(token, algorithmKey, algorithm).toString();
        return token;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        modelAndView.setViewName("authorize/tokenbased_oauth_submint");
        AppsTokenBasedDetails details = (AppsTokenBasedDetails) app;
        modelAndView.addObject("action", details.getRedirectUri());

        modelAndView.addObject("token", token);
        return modelAndView;
    }

    @Override
    public String serialize() {
        return token;
    }

}
