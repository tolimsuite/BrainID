package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MigrationsControllerTest {

    private MigrationJobApplicationService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(MigrationJobApplicationService.class);
        UserInfo user = new UserInfo();
        user.setId("admin-1");
        user.setUsername("admin");
        user.setInstId("inst-1");
        HandlerMethodArgumentResolver resolver = new HandlerMethodArgumentResolver() {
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
        };
        mockMvc = MockMvcBuilders.standaloneSetup(new MigrationsController(service))
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(resolver)
                .build();
    }

    @Test
    void createCsvReturnsCreatedWithALocation() throws Exception {
        when(service.createCsv(any(), any())).thenReturn(job("job-1", "PENDING"));

        mockMvc.perform(multipart("/migrations/csv")
                        .file(new MockMultipartFile("file", "users.csv", "text/csv",
                                "login\nsara\n".getBytes()))
                        .param("name", "Q3 import")
                        .param("mapping", "{\"users\": {\"username\": \"login\"}}")
                        .param("dryRun", "true"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "http://localhost" + ApiVersion.PREFIX + "/migrations/job-1"))
                .andExpect(jsonPath("$.id").value("job-1"))
                .andExpect(jsonPath("$.status").value("PENDING"));

        ArgumentCaptor<MigrationViews.CsvMigrationForm> form =
                ArgumentCaptor.forClass(MigrationViews.CsvMigrationForm.class);
        verify(service).createCsv(form.capture(), any(UserInfo.class));
        assertThat(form.getValue().name()).isEqualTo("Q3 import");
        assertThat(form.getValue().mapping()).contains("login");
        assertThat(form.getValue().dryRun()).isTrue();
        assertThat(form.getValue().file().getOriginalFilename()).isEqualTo("users.csv");
    }

    @Test
    void createCsvWithoutANameReturnsBadRequest() throws Exception {
        mockMvc.perform(multipart("/migrations/csv")
                        .file(new MockMultipartFile("file", "users.csv", "text/csv",
                                "login\nsara\n".getBytes()))
                        .param("mapping", "{\"users\": {\"username\": \"login\"}}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).createCsv(any(), any());
    }

    @Test
    void startWithoutABodyRunsTheJob() throws Exception {
        when(service.start(eq("job-1"), isNull(), any(UserInfo.class)))
                .thenReturn(job("job-1", "RUNNING"));

        mockMvc.perform(post("/migrations/job-1/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"));
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mockMvc.perform(delete("/migrations/job-1"))
                .andExpect(status().isNoContent());

        verify(service).delete(eq("job-1"), any(UserInfo.class));
    }

    @Test
    void deleteOfAnActiveJobReturnsConflict() throws Exception {
        doThrow(new ConflictException("MIGRATION_JOB_NOT_DELETABLE",
                "Only completed or failed migration jobs can be deleted: job-1"))
                .when(service).delete(eq("job-1"), any(UserInfo.class));

        mockMvc.perform(delete("/migrations/job-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MIGRATION_JOB_NOT_DELETABLE"));
    }

    private static MigrationViews.JobDetailView job(String id, String status) {
        return new MigrationViews.JobDetailView(id, "Q3 import", "CSV", status, true, null,
                new MigrationViews.SourceView("users.csv", null, null, null, null),
                new MigrationViews.MappingView(
                        List.of(new MigrationViews.ColumnMapping("username", "login")),
                        List.of(), List.of()),
                "admin", Instant.parse("2026-05-01T00:00:00Z"), null, null);
    }
}