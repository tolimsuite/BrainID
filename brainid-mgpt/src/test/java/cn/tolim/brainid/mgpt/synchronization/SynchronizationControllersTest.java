package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.error.NotFoundException;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SynchronizationControllersTest {

    private SynchronizationApplicationService service;
    private MockMvc connectors;
    private MockMvc mappings;
    private MockMvc synchronizers;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        service = mock(SynchronizationApplicationService.class);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
        HandlerMethodArgumentResolver resolver = new CurrentUserResolver(currentUser);
        connectors = mvc(new ConnectorsController(service), resolver);
        mappings = mvc(new SynchronizerMappingsController(service), resolver);
        synchronizers = mvc(new SynchronizersController(service), resolver);
    }

    @Test
    void connectorEndpointsCoverPaginationAndCrud() throws Exception {
        when(service.connectors(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(sampleConnector())));
        when(service.connector(eq("conn-1"), any())).thenReturn(sampleConnector());

        connectors.perform(get("/config/connectors/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.records").value(1))
                .andExpect(jsonPath("$.data.rows[0].id").value("conn-1"));
        connectors.perform(get("/config/connectors/get/conn-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.connName").value("LDAP connector"));
        connectors.perform(post("/config/connectors/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"justInTime\":0}"))
                .andExpect(status().isOk());
        connectors.perform(put("/config/connectors/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"justInTime\":0}"))
                .andExpect(status().isOk());
        connectors.perform(delete("/config/connectors/delete?ids=conn-1"))
                .andExpect(status().isOk());
    }

    @Test
    void synchronizerMappingEndpointsUseLegacyPaths() throws Exception {
        when(service.mappings(eq(7L), any())).thenReturn(
                List.of(sampleMapping()));
        when(service.mapping(eq(9L), any())).thenReturn(sampleMapping());

        mappings.perform(get("/config/synchronizers/mapping-list/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(9));
        mappings.perform(get("/config/synchronizers/mapping-get/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.syncId").value(7));
        mappings.perform(delete("/config/synchronizers/mapping-delete/9"))
                .andExpect(status().isOk());
        mappings.perform(post("/config/synchronizers/mapping-add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":9,\"syncId\":7}"))
                .andExpect(status().isOk());
        mappings.perform(put("/config/synchronizers/mapping-update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":9,\"syncId\":7}"))
                .andExpect(status().isOk());
    }

    @Test
    void synchronizerEndpointsCoverPaginationCrudAndExecution() throws Exception {
        when(service.synchronizers(any(), any())).thenReturn(
                new PageResult<>(1, 1, 1, 1, List.of(sampleSynchronizer())));
        when(service.synchronizer(eq("sync-1"), any()))
                .thenReturn(sampleSynchronizer());

        synchronizers.perform(get("/config/synchronizers/fetch?pageNumber=1&pageSize=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.rows[0].service").value("ldapSynchronizerService"));
        synchronizers.perform(get("/config/synchronizers/get/sync-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("LDAP sync"));
        synchronizers.perform(post("/config/synchronizers/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"syncStartTime\":0}"))
                .andExpect(status().isOk());
        synchronizers.perform(put("/config/synchronizers/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"syncStartTime\":0}"))
                .andExpect(status().isOk());
        synchronizers.perform(delete("/config/synchronizers/delete?ids=sync-1"))
                .andExpect(status().isOk());
        synchronizers.perform(post("/config/synchronizers/synchr?id=sync-1"))
                .andExpect(status().isOk());
    }

    @Test
    void missingSynchronizerServiceReturnsSafeNotFoundProblem() throws Exception {
        doThrow(new NotFoundException("SYNCHRONIZER_SERVICE_NOT_FOUND",
                "Synchronizer service was not found"))
                .when(service).execute(eq("missing"), any(), any());

        synchronizers.perform(post("/config/synchronizers/synchr?id=missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("SYNCHRONIZER_SERVICE_NOT_FOUND"))
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void synchronizerRunAcceptsModeAndReturnsReports() throws Exception {
        when(service.execute(eq("sync-1"), any(), any())).thenReturn(
                new SynchronizationViews.SyncRunResponse(List.of(
                        new SynchronizationViews.SynchronizerRun(
                                "sync-1", "MIGRATION", "2026-01-02T03:04:05Z",
                                new SynchronizationViews.MigrationReport(2, 3, 0, 0)))));

        synchronizers.perform(post("/config/synchronizers/synchr?id=sync-1&mode=MIGRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.runs[0].mode").value("MIGRATION"))
                .andExpect(jsonPath("$.data.runs[0].report.created").value(2))
                .andExpect(jsonPath("$.data.runs[0].report.updated").value(3));
    }

    @Test
    void synchronizerCheckpointsAreListedAndDeleted() throws Exception {
        when(service.checkpoints(eq("sync-1"), any())).thenReturn(
                new SynchronizationViews.SyncCheckpointList("sync-1", List.of(
                        new SynchronizationViews.SyncCheckpointView(
                                "checkpoint-1", "USERS", "2026-01-02T03:04:05Z", null))));

        synchronizers.perform(get("/config/synchronizers/sync-1/checkpoints"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.synchronizerId").value("sync-1"))
                .andExpect(jsonPath("$.checkpoints[0].resource").value("USERS"));
        synchronizers.perform(delete("/config/synchronizers/sync-1/checkpoints/USERS"))
                .andExpect(status().isNoContent());
    }

    private static MockMvc mvc(Object controller,
                               HandlerMethodArgumentResolver resolver) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(resolver)
                .build();
    }

    private static SynchronizationViews.Connector sampleConnector() {
        return new SynchronizationViews.Connector(
                "conn-1", "LDAP connector", 0, "0 0/30 * * * ?",
                "ldap://example.test", "cn=admin", "cipher", "(objectClass=*)",
                null, null, null, null, null, "1", "inst-1", "BrainID");
    }

    private static SynchronizationViews.Synchronizer sampleSynchronizer() {
        return new SynchronizationViews.Synchronizer(
                "sync-1", 0, "LDAP sync", "LDAP", null, null,
                "0 0/30 * * * ?", "ldap://example.test", null,
                "cn=admin", "cipher", null, null, null, null,
                null, null, null, null, null, null, null, null, null,
                "1", "ldapSynchronizerService", "inst-1", "BrainID", null);
    }

    private static SynchronizationViews.SyncMapping sampleMapping() {
        return new SynchronizationViews.SyncMapping(
                9L, 7L, "name", "USER", "username", "Username",
                "name", "Name", null, null, null, null, null, "inst-1");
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
