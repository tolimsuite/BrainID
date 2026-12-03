package cn.tolim.brainid.communal.protocol.authorize.singlelogout;

import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import org.springframework.security.core.Authentication;

import java.util.HashMap;
import java.util.UUID;

public class SamlSingleLogout extends SingleLogout {

    public static final String LOGOUT_REQUEST_PARAMETER = "logoutRequest";

    public static final String logoutRequestMessage =
            "<samlp:LogoutRequest xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\" ID=\"%s\" Version=\"2.0\" "
                    + "IssueInstant=\"%s\"><saml:NameID xmlns:saml=\"urn:oasis:names:tc:SAML:2.0:assertion\">%s"
                    + "</saml:NameID><samlp:SessionIndex>%s</samlp:SessionIndex></samlp:LogoutRequest>";

    public SamlSingleLogout() {
        super();
    }

    @Override
    public void sendRequest(Authentication authentication, VisitedDto visited) {
        String requestMessage = String.format(logoutRequestMessage,
                UUID.randomUUID().toString(),
                DateUtils.getCurrentDateAsString(DateUtils.FORMAT_DATE_ISO_TIMESTAMP),
                authentication.getName(),
                visited.getTicket()
        );

        HashMap<String, Object> logoutParameters = new HashMap<String, Object>();
        logoutParameters.put(LOGOUT_REQUEST_PARAMETER, requestMessage);
        postMessage(visited.getLogoutUrl(), logoutParameters);
    }

}
