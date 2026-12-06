package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URI;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FederationOidcControllerTest {

    private FederationOidcService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(FederationOidcService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new FederationOidcController(service))
                .build();
    }

    @Test
    void redirectsToTheUpstreamAuthorizationEndpoint() throws Exception {
        URI target = URI.create("https://idp.example.test/authorize?state=state-1");
        when(service.authorize(eq("idp-1"), any())).thenReturn(target);

        mockMvc.perform(get(ApiVersion.PREFIX + "/sign/federation/oidc/idp-1/authorize"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", target.toString()));
    }

    @Test
    void forwardsTheCallbackParametersAndRedirectsToTheUc() throws Exception {
        URI target = URI.create("https://uc.example.test");
        when(service.callback(eq("idp-1"), eq("code-1"), eq("state-1"), isNull(), any()))
                .thenReturn(target);

        mockMvc.perform(get(ApiVersion.PREFIX + "/sign/federation/oidc/idp-1/callback")
                        .param("code", "code-1")
                        .param("state", "state-1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", target.toString()));
        verify(service).callback(eq("idp-1"), eq("code-1"), eq("state-1"), isNull(), any());
    }
}