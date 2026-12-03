package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConfigurationControllersTest {

    private ConfigurationApplicationService service;
    private MockMvc emailSenders;
    private MockMvc ldapContext;
    private MockMvc passwordPolicy;
    private MockMvc smsProvider;
    private MockMvc institutions;
    private MockMvc socialsProvider;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(ConfigurationApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
        HandlerMethodArgumentResolver currentUserResolver = new CurrentUserResolver(currentUser);
        emailSenders = mvc(new EmailSendersController(service), currentUserResolver);
        ldapContext = mvc(new LdapContextController(service), currentUserResolver);
        passwordPolicy = mvc(new PasswordPolicyController(service), currentUserResolver);
        smsProvider = mvc(new SmsProviderController(service), currentUserResolver);
        institutions = mvc(new InstitutionsController(service), currentUserResolver);
        socialsProvider = mvc(new SocialsProviderController(service), currentUserResolver);
    }

    @Test
    void emailSenderGetAndUpdateUseLegacyEnvelope() throws Exception {
        when(service.emailSender(any())).thenReturn(new ConfigurationViews.EmailSender(
                "inst-1", "mail", "plain", "smtp.example.test", 465,
                1, "sender@example.test", "utf-8", "smtp", 1,
                "inst-1", "BrainID", null, null, null, null, null));

        emailSenders.perform(get("/config/emailsenders/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.credentials").value("plain"));
        emailSenders.perform(put("/config/emailsenders/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"inst-1\",\"credentials\":\"plain\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void ldapContextGetTestAndUpdateAreMapped() throws Exception {
        when(service.ldapContext(any())).thenReturn(Optional.empty());
        when(service.testLdapContext(any())).thenReturn(true);

        ldapContext.perform(get("/config/ldapcontext/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        ldapContext.perform(request(POST, "/config/ldapcontext/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        ldapContext.perform(put("/config/ldapcontext/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"inst-1\",\"product\":\"OpenLDAP\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void passwordPolicyAndSmsProviderEndpointsPreserveEnvelope() throws Exception {
        when(service.passwordPolicy(any())).thenReturn(Optional.empty());
        when(service.smsProvider(any())).thenReturn(Optional.empty());

        passwordPolicy.perform(get("/config/passwordpolicy/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        passwordPolicy.perform(put("/config/passwordpolicy/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"policy\"}"))
                .andExpect(status().isOk());
        smsProvider.perform(get("/config/smsprovider/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        smsProvider.perform(put("/config/smsprovider/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"inst-1\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void institutionsAnyMethodsAreMapped() throws Exception {
        when(service.institution(any())).thenReturn(new InstitutionView(
                "inst-1", "BrainID", "BrainID", "IT", "CN", "Zhejiang",
                "Hangzhou", null, null, null, null, null, null,
                null, null, null, "example.test", "BrainID", "console.example.test",
                "BrainID", "/main"));

        institutions.perform(get("/config/institutions/get"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("inst-1"));
        institutions.perform(put("/config/institutions/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"inst-1\",\"name\":\"BrainID\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void socialProvidersCoverFetchQueryCrudAndPagination() throws Exception {
        when(service.socialProviders(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(sampleSocialProvider())));
        when(service.socialProvider(eq("social-1"), any()))
                .thenReturn(sampleSocialProvider());

        socialsProvider.perform(get("/config/socialsprovider/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.totalPage").value(1))
                .andExpect(jsonPath("$.data.records").value(1))
                .andExpect(jsonPath("$.data.rows[0].id").value("social-1"));
        socialsProvider.perform(get("/config/socialsprovider/query?provider=FEISHU"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        socialsProvider.perform(get("/config/socialsprovider/get/social-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("FEISHU"));
        socialsProvider.perform(request(POST, "/config/socialsprovider/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1,\"sortIndex\":0,\"userBind\":false}"))
                .andExpect(status().isOk());
        socialsProvider.perform(put("/config/socialsprovider/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":1,\"sortIndex\":0,\"userBind\":false}"))
                .andExpect(status().isOk());
        socialsProvider.perform(request(DELETE, "/config/socialsprovider/delete?ids=social-1"))
                .andExpect(status().isOk());
    }

    private static MockMvc mvc(Object controller,
                               HandlerMethodArgumentResolver currentUserResolver) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(currentUserResolver)
                .build();
    }

    private static ConfigurationViews.SocialProvider sampleSocialProvider() {
        return new ConfigurationViews.SocialProvider(
                "social-1", "FEISHU", "Feishu", null, "client",
                "secret", null, "true", 1, "false", 1,
                "inst-1", "BrainID", "https://example.test/callback", null,
                null, null, null, null, false, null, null, null, null);
    }

    private record CurrentUserResolver(UserInfo user)
            implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.hasParameterAnnotation(CurrentUser.class)
                    && parameter.getParameterType().equals(UserInfo.class);
        }

        @Override
        public Object resolveArgument(MethodParameter parameter,
                                      ModelAndViewContainer mavContainer,
                                      NativeWebRequest webRequest,
                                      WebDataBinderFactory binderFactory) {
            return user;
        }
    }
}
