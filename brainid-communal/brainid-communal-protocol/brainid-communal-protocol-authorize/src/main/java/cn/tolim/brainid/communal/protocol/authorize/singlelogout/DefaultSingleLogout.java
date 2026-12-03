package cn.tolim.brainid.communal.protocol.authorize.singlelogout;

import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import org.springframework.security.core.Authentication;

import java.util.HashMap;
import java.util.UUID;

public class DefaultSingleLogout extends SingleLogout {

    @Override
    public void sendRequest(Authentication authentication, VisitedDto visited) {
        HashMap<String, Object> logoutParameters = new HashMap<String, Object>();
        logoutParameters.put("id", UUID.randomUUID().toString());
        logoutParameters.put("principal", authentication.getName());
        logoutParameters.put("request", "logoutRequest");
        logoutParameters.put("issueInstant", DateUtils.getCurrentDateAsString(DateUtils.FORMAT_DATE_ISO_TIMESTAMP));
        logoutParameters.put("ticket", visited.getTicket());
        postMessage(visited.getLogoutUrl(), logoutParameters);

    }

}
