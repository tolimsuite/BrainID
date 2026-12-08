package cn.tolim.brainid.protocol.saml2.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.saml2.FakeSamlSessionTerminator;
import cn.tolim.brainid.protocol.saml2.SamlTestConfiguration;
import cn.tolim.brainid.protocol.saml2.SamlTestRequests;
import cn.tolim.brainid.protocol.saml2.config.SamlWebConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = SamlLogoutController.class)
@Import({SamlWebConfiguration.class, SamlTestConfiguration.class, SamlExceptionHandler.class})
class SamlLogoutControllerTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FakeSamlSessionTerminator sessionTerminator;

    @BeforeEach
    void setUp() {
        sessionTerminator.reset();
    }

    @Test
    void relaysTheLogoutRequestAndItsRelayStateToTheServiceProvider() throws Exception {
        LogoutRequest request = SamlTestRequests.logoutRequest(
                "_logout-1", SamlTestConfiguration.SP_ENTITY_ID, NOW);
        request.setDestination(SamlTestConfiguration.sloUrl());

        mockMvc.perform(post(ApiVersion.path("saml2/slo"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("SAMLRequest", SamlTestRequests.post(SamlTestRequests.document(request)))
                        .param("RelayState", "relay-1"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("action=\"" + SamlTestConfiguration.SP_SLO_URL + "\"")))
                .andExpect(content().string(containsString("name=\"RelayState\" value=\"relay-1\"")));
        assertThat(sessionTerminator.terminations()).isEqualTo(1);
    }

    @Test
    void answersARejectedRequestWithASamlStatusMessage() throws Exception {
        LogoutRequest request = SamlTestRequests.logoutRequest(
                "_logout-2", "https://unknown.example.com/metadata", NOW);

        mockMvc.perform(get(ApiVersion.path("saml2/slo"))
                        .param("SAMLRequest", SamlTestRequests.redirect(SamlTestRequests.document(request))))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("urn:oasis:names:tc:SAML:2.0:status:Requester")))
                .andExpect(content().string(not(containsString("Exception"))));
        assertThat(sessionTerminator.terminations()).isZero();
    }

    @Test
    void rejectsAnUnsolicitedLogoutResponse() throws Exception {
        mockMvc.perform(post(ApiVersion.path("saml2/slo"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("SAMLResponse", SamlTestRequests.post(SamlTestRequests.document(
                                SamlTestRequests.logoutResponse(
                                        "_response-1", SamlTestConfiguration.SP_ENTITY_ID, "_unknown")))))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("urn:oasis:names:tc:SAML:2.0:status:Requester")));
    }

    @Test
    void hidesTheReasonOfAResponderFailure() throws Exception {
        LogoutRequest request = SamlTestRequests.logoutRequest(
                "_logout-3", SamlTestConfiguration.NO_SLO_SP_ENTITY_ID, NOW);
        request.setDestination(SamlTestConfiguration.sloUrl());

        mockMvc.perform(post(ApiVersion.path("saml2/slo"))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("SAMLRequest", SamlTestRequests.post(SamlTestRequests.document(request))))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(containsString("urn:oasis:names:tc:SAML:2.0:status:Responder")))
                .andExpect(content().string(containsString("The identity provider cannot process the request")))
                .andExpect(content().string(not(containsString("single logout service URL"))));
        assertThat(sessionTerminator.terminations()).isZero();
    }
}