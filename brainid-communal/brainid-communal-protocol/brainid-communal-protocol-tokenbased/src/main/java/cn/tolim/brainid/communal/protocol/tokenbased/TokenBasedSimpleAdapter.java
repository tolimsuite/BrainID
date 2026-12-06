package cn.tolim.brainid.communal.protocol.tokenbased;

import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.util.Date;

public class TokenBasedSimpleAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(TokenBasedSimpleAdapter.class);
    String token = "";

    @Override
    public Object generateInfo() {
        AppsTokenBasedDetails details = (AppsTokenBasedDetails) app;

        String tokenUsername = userInfo.getUsername();

        if (details.getUserPropertys() != null && !"".equals(details.getUserPropertys())) {
            if (details.getUserPropertys().indexOf("userId") > -1) {
                tokenUsername = userInfo.getId();
            } else if (details.getUserPropertys().indexOf("username") > -1) {
                tokenUsername = userInfo.getUsername();
            } else if (details.getUserPropertys().indexOf("email") > -1) {
                tokenUsername = userInfo.getEmail();
            } else if (details.getUserPropertys().indexOf("windowsAccount") > -1) {
                tokenUsername = userInfo.getWindowsAccount();
            } else if (details.getUserPropertys().indexOf("employeeNumber") > -1) {
                tokenUsername = userInfo.getEmployeeNumber();
            } else if (details.getUserPropertys().indexOf("department") > -1) {
                tokenUsername = userInfo.getDepartmentId();
            } else if (details.getUserPropertys().indexOf("departmentId") > -1) {
                tokenUsername = userInfo.getDepartment();
            }
        }

        Date currentDate = new Date();
        _logger.debug("UTC Local current date : " + DateUtils.toUtcLocal(currentDate));
        _logger.debug("UTC  current Date : " + DateUtils.toUtc(currentDate));

        token = tokenUsername + "@@" + DateUtils.toUtc(currentDate);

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
