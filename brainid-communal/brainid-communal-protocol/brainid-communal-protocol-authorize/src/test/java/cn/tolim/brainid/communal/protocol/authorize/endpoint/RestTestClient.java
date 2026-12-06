package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.pac4j.cas.client.rest.CasRestFormClient;
import org.pac4j.cas.config.CasConfiguration;
import org.pac4j.cas.credentials.authenticator.CasRestAuthenticator;
import org.pac4j.cas.profile.CasProfile;
import org.pac4j.cas.profile.CasRestProfile;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.credentials.TokenCredentials;
import org.pac4j.core.credentials.UsernamePasswordCredentials;
import org.pac4j.core.exception.HttpAction;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Map;
import java.util.Set;

public class RestTestClient {

    public static void main(String[] args) throws HttpAction {
        final String casUrlPrefix = "http://oauth.tolim.cn" + ApiVersion.PREFIX + "/authz/cas/";
        String username = "admin";
        String password = "brainid";
        String serviceUrl = "http://cas.demo.tolim.cn:9521/demo-cas/";
        CasConfiguration casConfiguration = new CasConfiguration(casUrlPrefix);
        final CasRestFormClient client = new CasRestFormClient(casConfiguration, "username", "password");
        final MockHttpServletRequest request = new MockHttpServletRequest();
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final WebContext webContext = null;
        casConfiguration.init();
        UsernamePasswordCredentials credentials = new UsernamePasswordCredentials(username, password);
        CasRestAuthenticator restAuthenticator = new CasRestAuthenticator(casConfiguration);
        restAuthenticator.validate(credentials, webContext);
        final CasRestProfile profile = (CasRestProfile) credentials.getUserProfile();
        final TokenCredentials casCredentials = client.requestServiceTicket(serviceUrl, profile, webContext);
        final CasProfile casProfile = client.validateServiceTicket(serviceUrl, casCredentials, webContext);

        Map<String, Object> attributes = casProfile.getAttributes();
        Set<Map.Entry<String, Object>> mapEntries = attributes.entrySet();
        for (Map.Entry<String, Object> entry : mapEntries) {
            System.out.println(entry.getKey() + ":" + entry.getValue());
        }
        client.destroyTicketGrantingTicket(profile, webContext);
    }
}
