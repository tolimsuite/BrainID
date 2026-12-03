package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DataPolicyControllerTest {

    private DataPolicyApplicationService dataPolicyService;
    private AuthorizationSimulationApplicationService simulationService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        dataPolicyService = mock(DataPolicyApplicationService.class);
        simulationService = mock(AuthorizationSimulationApplicationService.class);
        UserInfo currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new DataPolicyController(dataPolicyService),
                        new AuthorizationSimulationController(simulationService))
                .setCustomArgumentResolvers(new FixedCurrentUserResolver(currentUser))
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .build();
    }

    @Test
    void fetchReturnsPageWithoutEnvelope() throws Exception {
        DataPolicyView view = sampleView();
        when(dataPolicyService.fetch(any(DataPolicyFetchQuery.class), any(UserInfo.class)))
                .thenReturn(new DataPolicyPageResponse(
                        1, 20, 1, 1, 1, List.of(view)));

        mockMvc.perform(get("/permissions/dataPolicies/fetch")
                        .param("appId", "app-1")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records").value(1))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.totalPage").value(1))
                .andExpect(jsonPath("$.rows[0].dataset").value("orders"));
    }

    @Test
    void createReturnsCreatedLocationAndRepresentation() throws Exception {
        when(dataPolicyService.create(any(DataPolicyCreateRequest.class), any(UserInfo.class)))
                .thenReturn(sampleView());

        mockMvc.perform(post("/permissions/dataPolicies/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/apis/brainid.tolim.cn/v1alpha1/permissions/dataPolicies/dp-1"))
                .andExpect(jsonPath("$.id").value("dp-1"));
    }

    @Test
    void createAcceptsNestedConditionRowFilterAndColumnMaskDsl() throws Exception {
        when(dataPolicyService.create(any(DataPolicyCreateRequest.class), any(UserInfo.class)))
                .thenReturn(sampleView());

        mockMvc.perform(post("/permissions/dataPolicies/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"appId":"app-1","dataset":"orders","action":"read",
                                 "subjectType":"USER","subjectId":"u-1",
                                 "effect":"ALLOW","scope":"CUSTOM",
                                 "conditions":[
                                   {"source":"SUBJECT","field":"userId","op":"EQ",
                                    "values":[{"type":"STRING","value":"u-1"}]}
                                 ],
                                 "rowFilter":{
                                   "any":[
                                     {"all":[
                                       {"field":"department_id","op":"IN",
                                        "values":[{"type":"STRING_LIST",
                                                   "value":"d-1,d-2"}]}
                                     ]}
                                   ]
                                 },
                                 "columnMasks":[
                                   {"column":"phone","strategy":"PARTIAL",
                                    "keepPrefix":3,"keepSuffix":4,"mask":"*"}
                                 ]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("dp-1"));
    }

    @Test
    void invalidCreateReturnsProblemDetail() throws Exception {
        mockMvc.perform(post("/permissions/dataPolicies/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"appId":"app-1","dataset":"X","subjectType":"USER",
                                 "subjectId":"u-1","effect":"ALLOW","scope":"ALL"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void createRejectsUnknownRootField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/add"),
                addRootField(validCreateJson(), "unexpected", "true"));
    }

    @Test
    void createRejectsUnknownConditionField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/add"), """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"ALL","conditions":[
                   {"source":"SUBJECT","field":"userId","op":"EQ",
                    "values":[{"type":"STRING","value":"u-1"}],
                    "unexpected":true}
                 ]}
                """);
    }

    @Test
    void createRejectsUnknownAttributeValueField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/add"), """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"ALL","conditions":[
                   {"source":"SUBJECT","field":"userId","op":"EQ",
                    "values":[{"type":"STRING","value":"u-1","unexpected":true}]}
                 ]}
                """);
    }

    @Test
    void createRejectsUnknownRowFilterNodeField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/add"), """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"CUSTOM","rowFilter":{
                   "any":[{"field":"owner_id","op":"EQ",
                           "values":[{"type":"STRING","value":"u-1"}],
                           "unexpected":true}]
                 }}
                """);
    }

    @Test
    void createRejectsUnknownColumnMaskField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/add"), """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"ALL","columnMasks":[
                   {"column":"phone","strategy":"PARTIAL","keepPrefix":3,
                    "keepSuffix":4,"mask":"*","unexpected":true}
                 ]}
                """);
    }

    @Test
    void updateRejectsUnknownRootField() throws Exception {
        String update = """
                {"id":"dp-1","appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"ALL"}
                """;
        assertBadRequest(put("/permissions/dataPolicies/update"),
                addRootField(update, "unexpected", "true"));
    }

    @Test
    void validateRejectsUnknownNestedConditionField() throws Exception {
        assertBadRequest(post("/permissions/dataPolicies/validate"), """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "scope":"ALL","conditions":[
                   {"source":"SUBJECT","field":"userId","op":"EQ",
                    "values":[{"type":"STRING","value":"u-1"}],
                    "unexpected":true}
                 ]}
                """);
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/permissions/dataPolicies/delete")
                        .param("ids", "dp-1", "dp-2"))
                .andExpect(status().isNoContent());
        verify(dataPolicyService).delete(eq(List.of("dp-1", "dp-2")), any(UserInfo.class));
    }

    @Test
    void deleteRejectsMissingIds() throws Exception {
        mockMvc.perform(delete("/permissions/dataPolicies/delete"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void deleteRejectsBlankIds() throws Exception {
        mockMvc.perform(delete("/permissions/dataPolicies/delete")
                        .param("ids", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void validateReturnsFieldErrors() throws Exception {
        when(dataPolicyService.validate(any(DataPolicyValidateRequest.class),
                any(UserInfo.class))).thenReturn(new DataPolicyValidateResponse(
                false, List.of(new DataPolicyValidationError("scope", "invalid"))));

        mockMvc.perform(post("/permissions/dataPolicies/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("scope"));
    }

    @Test
    void simulationReturnsDecisionView() throws Exception {
        when(simulationService.simulate(any(AuthorizationSimulationRequest.class),
                any(UserInfo.class))).thenReturn(new AuthorizationSimulationResponse(
                true, DecisionMode.ALL, null, null, List.of(), null, null));

        mockMvc.perform(post("/permissions/authorizations/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":"u-1","appId":"app-1","requests":[
                                  {"code":"api:order:read"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));
    }

    @Test
    void simulationAcceptsResourcePrefixedAttributes() throws Exception {
        when(simulationService.simulate(any(AuthorizationSimulationRequest.class),
                any(UserInfo.class))).thenReturn(new AuthorizationSimulationResponse(
                true, DecisionMode.ALL, null, null, List.of(), null, null));

        mockMvc.perform(post("/permissions/authorizations/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(simulationWithAttribute("resource.ownerId")))
                .andExpect(status().isOk());
    }

    @Test
    void simulationRejectsBareAttributeName() throws Exception {
        mockMvc.perform(post("/permissions/authorizations/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(simulationWithAttribute("ownerId")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void simulationRejectsUnknownAttributePrefix() throws Exception {
        mockMvc.perform(post("/permissions/authorizations/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(simulationWithAttribute("subject.ownerId")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private static String validCreateJson() {
        return """
                {"appId":"app-1","dataset":"orders","action":"read",
                 "subjectType":"USER","subjectId":"u-1","effect":"ALLOW",
                 "priority":10,"scope":"ALL","status":1}
                """;
    }

    private static String addRootField(String json, String name, String value) {
        int end = json.lastIndexOf('}');
        return json.substring(0, end) + ",\"" + name + "\":" + value + "}";
    }

    private static String simulationWithAttribute(String name) {
        return """
                {"userId":"u-1","appId":"app-1","requests":[
                  {"code":"api:order:read","data":{
                    "dataset":"orders","action":"read","attributes":[
                      {"name":"%s","value":{"type":"STRING","value":"u-1"}}
                    ]
                  }}
                ]}
                """.formatted(name);
    }

    private void assertBadRequest(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String content) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private static DataPolicyView sampleView() {
        return new DataPolicyView(
                "dp-1", "inst-1", "app-1", "orders", "read",
                DataPolicySubjectType.USER, "u-1", DataPolicyEffect.ALLOW,
                10, List.of(), DataScope.ALL, null, List.of(), 1,
                "admin-1", null, null, null);
    }

    private record FixedCurrentUserResolver(UserInfo currentUser)
            implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parameter) {
            return parameter.hasParameterAnnotation(CurrentUser.class)
                    && parameter.getParameterType().isAssignableFrom(UserInfo.class);
        }

        @Override
        public Object resolveArgument(MethodParameter parameter,
                                      ModelAndViewContainer mavContainer,
                                      NativeWebRequest webRequest,
                                      WebDataBinderFactory binderFactory) {
            return currentUser;
        }
    }
}
