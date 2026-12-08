package cn.tolim.brainid.protocol.cas.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.cas.CasTestConfiguration;
import cn.tolim.brainid.protocol.cas.MutableClock;
import cn.tolim.brainid.protocol.cas.config.CasWebConfiguration;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.service.CasTicketService;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = CasValidationController.class)
@Import({CasWebConfiguration.class, CasTestConfiguration.class})
class CasValidationControllerTest {

    private static final ProtocolSubject ALICE = new ProtocolSubject(42L, "acme", "alice", "Alice");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CasTicketService tickets;

    @Autowired
    private MutableClock clock;

    @Test
    void validatesCas20TicketWithUserOnly() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(header().string("Cache-Control", "no-cache, no-store, max-age=0"))
                .andExpect(content().string(
                        containsString("<cas:authenticationSuccess><cas:user>alice</cas:user>")))
                .andExpect(content().string(not(containsString("<cas:attributes>"))));
    }

    @Test
    void validatesCas30TicketWithAttributes() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/p3/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("<cas:attributes>"
                        + "<cas:accountId>42</cas:accountId>"
                        + "<cas:tenantId>acme</cas:tenantId>"
                        + "<cas:username>alice</cas:username>"
                        + "<cas:displayName>Alice</cas:displayName>"
                        + "</cas:attributes>")));
    }

    @Test
    void servesProxyValidateAsValidationAlias() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/proxyValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<cas:user>alice</cas:user>")));
    }

    @Test
    void rejectsProxyGrantingRequest() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/p3/proxyValidate", CasTestConfiguration.SERVICE_URL, ticket)
                        .queryParam("pgtUrl", "https://app.example.com/proxy-callback"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "<cas:authenticationFailure code=\"INVALID_PROXY_CALLBACK\">")));
    }

    @Test
    void rejectsReplayedTicketWithoutRevealingTheUser() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);
        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk());

        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "<cas:authenticationFailure code=\"INVALID_TICKET\">ticket is not recognized")))
                .andExpect(content().string(not(containsString("alice"))));
    }

    @Test
    void rejectsUnknownTicket() throws Exception {
        mockMvc.perform(validateRequest(
                        "cas/serviceValidate",
                        CasTestConfiguration.SERVICE_URL,
                        "ST-abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_TICKET\"")));
    }

    @Test
    void rejectsMalformedTicket() throws Exception {
        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, "not-a-ticket"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_TICKET_SPEC\"")));
    }

    @Test
    void rejectsOversizedServiceAndTicketParameters() throws Exception {
        String oversizedService = "https://app.example.com/" + "a".repeat(3000);
        String oversizedTicket = "ST-" + "a".repeat(300);

        mockMvc.perform(validateRequest("cas/serviceValidate", oversizedService, "ST-abc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_REQUEST\"")));
        mockMvc.perform(validateRequest(
                        "cas/serviceValidate", CasTestConfiguration.SERVICE_URL, oversizedTicket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_TICKET_SPEC\"")));
    }

    @Test
    void rejectsMissingTicketParameter() throws Exception {
        mockMvc.perform(get(ApiVersion.path("cas/serviceValidate"))
                        .queryParam("service", CasTestConfiguration.SERVICE_URL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_REQUEST\"")))
                .andExpect(content().string(containsString("ticket parameter is required")));
    }

    @Test
    void rejectsServiceThatIsNotRegistered() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/serviceValidate", "https://evil.example.com/callback", ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_SERVICE\"")));
    }

    @Test
    void rejectsTicketIssuedForAnotherService() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest(
                        "cas/serviceValidate", CasTestConfiguration.OTHER_SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("code=\"INVALID_SERVICE\"")))
                .andExpect(content().string(containsString("ticket was issued for a different service")));
    }

    @Test
    void validatesCas10TicketInPlainText() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/validate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("yes\nalice\n"));
    }

    @Test
    void rejectsCas10TicketInPlainText() throws Exception {
        mockMvc.perform(validateRequest("cas/validate", CasTestConfiguration.SERVICE_URL, "ST-unknown"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("no\n\n"));
    }

    @Test
    void escapesUserAndAttributesInXml() throws Exception {
        ProtocolSubject subject = new ProtocolSubject(7L, "acme", "al<ice>", "Alice & <Ops>");
        String ticket = issue(CasTestConfiguration.SERVICE_URL, subject);

        mockMvc.perform(validateRequest("cas/p3/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<cas:user>al&lt;ice&gt;</cas:user>")))
                .andExpect(content().string(containsString(
                        "<cas:displayName>Alice &amp; &lt;Ops&gt;</cas:displayName>")))
                .andExpect(content().string(not(containsString("<cas:user>al<ice></cas:user>"))));
    }

    @Test
    void validatesWhenTheProxyCallbackParameterIsEmpty() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket)
                        .queryParam("pgtUrl", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<cas:authenticationSuccess>")))
                .andExpect(content().string(not(containsString("INVALID_PROXY_CALLBACK"))));
    }

    @Test
    void rejectsAnExpiredTicket() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);
        clock.advance(Duration.ofMinutes(2));

        mockMvc.perform(validateRequest("cas/serviceValidate", CasTestConfiguration.SERVICE_URL, ticket))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "<cas:authenticationFailure code=\"INVALID_TICKET\">ticket has expired")));
    }

    @Test
    void answersNoForAnUnregisteredServiceOnTheCas10Endpoint() throws Exception {
        String ticket = issue(CasTestConfiguration.SERVICE_URL, ALICE);

        mockMvc.perform(validateRequest("cas/validate", "https://evil.example.com/callback", ticket))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("no\n\n"));
    }

    private String issue(String serviceUrl, ProtocolSubject subject) {
        CasServiceUrl service = CasServiceUrl.parse(serviceUrl).orElseThrow();
        return tickets.issue(service, subject);
    }

    private static MockHttpServletRequestBuilder validateRequest(String path, String service, String ticket) {
        return get(ApiVersion.path(path))
                .queryParam("service", service)
                .queryParam("ticket", ticket);
    }
}