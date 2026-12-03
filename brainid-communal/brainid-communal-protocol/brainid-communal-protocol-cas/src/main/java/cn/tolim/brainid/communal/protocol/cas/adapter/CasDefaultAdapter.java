package cn.tolim.brainid.communal.protocol.cas.adapter;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.cas.response.ServiceResponseBuilder;
import org.apache.commons.codec.binary.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.nio.charset.StandardCharsets;

public class CasDefaultAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(CasDefaultAdapter.class);

    ServiceResponseBuilder serviceResponseBuilder;

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {

        return modelAndView;
    }

    public String base64Attr(String attrValue) {
        return (attrValue == null ? "" : "base64:" + Base64.encodeBase64String(attrValue.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public Object generateInfo() {
        String user = getValueByUserAttr(userInfo, ((AppsCasDetails) this.app).getCasUser());
        _logger.debug("cas user {}", user);
        serviceResponseBuilder.success().setUser(user);

        serviceResponseBuilder.setAttribute("uid", userInfo.getId());
        serviceResponseBuilder.setAttribute("username", userInfo.getUsername());
        serviceResponseBuilder.setAttribute("displayName", base64Attr(userInfo.getDisplayName()));
        serviceResponseBuilder.setAttribute("firstName", base64Attr(userInfo.getGivenName()));
        serviceResponseBuilder.setAttribute("lastname", base64Attr(userInfo.getFamilyName()));
        serviceResponseBuilder.setAttribute("mobile", userInfo.getMobile());
        serviceResponseBuilder.setAttribute("birthday", userInfo.getBirthDate());
        serviceResponseBuilder.setAttribute("gender", userInfo.getGender() + "");

        serviceResponseBuilder.setAttribute("employeeNumber", userInfo.getEmployeeNumber());
        serviceResponseBuilder.setAttribute("title", base64Attr(userInfo.getJobTitle()));
        serviceResponseBuilder.setAttribute("email", userInfo.getWorkEmail());
        serviceResponseBuilder.setAttribute("department", base64Attr(userInfo.getDepartment()));
        serviceResponseBuilder.setAttribute("departmentId", userInfo.getDepartmentId());
        serviceResponseBuilder.setAttribute("workRegion", base64Attr(userInfo.getWorkRegion()));
        serviceResponseBuilder.setAttribute("institution", userInfo.getInstId());
        serviceResponseBuilder.setAttribute(WebConstants.ONLINE_TICKET_NAME, principal.getSessionId());

        return serviceResponseBuilder;
    }

    public void setServiceResponseBuilder(ServiceResponseBuilder serviceResponseBuilder) {
        this.serviceResponseBuilder = serviceResponseBuilder;
    }

}
