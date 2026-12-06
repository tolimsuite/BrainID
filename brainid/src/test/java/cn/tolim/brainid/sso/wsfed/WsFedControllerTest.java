package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.sso.support.SsoExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WsFedControllerTest {

    private static final String ENDPOINT = ApiVersion.PREFIX + "/sign/wsfed";

    private static final String REALM = "https://rp.example";

    private static final String REPLY = "https://rp.example/callback";

    private final WsFedService wsFedService = mock(WsFedService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new WsFedController(wsFedService))
                .setControllerAdvice(new SsoExceptionHandler("/problems"))
                .build();
    }

    @Test
    void signInWithoutSessionRedirectsToLogin() throws Exception {
        when(wsFedService.handle(any(WsFedRequest.class), any()))
                .thenReturn(new WsFedOutcome.Redirect(
                        ApiVersion.PREFIX + "/sign/login?continue=%2Fback"));

        mockMvc.perform(get(ENDPOINT)
                        .param("wa", "wsignin1.0")
                        .param("wtrealm", REALM)
                        .param("wreply", REPLY)
                        .param("wctx", "state-1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location",
                        ApiVersion.PREFIX + "/sign/login?continue=%2Fback"));
    }

    @Test
    void formPostOutcomeReturnsEscapedHtmlPage() throws Exception {
        when(wsFedService.handle(any(WsFedRequest.class), any()))
                .thenReturn(new WsFedOutcome.FormPost(REPLY,
                        "<t:RequestedSecurityToken>token</t:RequestedSecurityToken>",
                        "\"><script>alert(1)</script>"));

        mockMvc.perform(get(ENDPOINT)
                        .param("wa", "wsignin1.0")
                        .param("wtrealm", REALM)
                        .param("wreply", REPLY))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(content().string(containsString(
                        "value=\"&lt;t:RequestedSecurityToken&gt;token"
                                + "&lt;/t:RequestedSecurityToken&gt;\"")))
                .andExpect(content().string(containsString(
                        "value=\"&quot;&gt;&lt;script&gt;alert(1)&lt;/script&gt;\"")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test
    void invalidReplyUrlIsRejectedWithProblemDetail() throws Exception {
        mockMvc.perform(get(ENDPOINT)
                        .param("wa", "wsignin1.0")
                        .param("wtrealm", REALM)
                        .param("wreply", "/callback"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WSFED_REPLY_INVALID"));

        verifyNoInteractions(wsFedService);
    }

    @Test
    void missingActionIsRejectedWithProblemDetail() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("wtrealm", REALM))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WSFED_ACTION_INVALID"));

        verifyNoInteractions(wsFedService);
    }
}