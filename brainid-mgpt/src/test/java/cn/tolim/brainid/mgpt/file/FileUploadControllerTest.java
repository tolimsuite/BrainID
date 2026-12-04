package cn.tolim.brainid.mgpt.file;

import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileUploadControllerTest {

    private FileUploadService fileUploadService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        fileUploadService = mock(FileUploadService.class);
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
        mockMvc = MockMvcBuilders
                .standaloneSetup(new FileUploadController(
                        new FileUploadApplicationService(
                                fileUploadService, 4096L,
                                "image/png,image/jpeg,application/xml,text/xml,"
                                        + "application/x-pem-file")))
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(resolver)
                .build();
    }

    @Test
    void missingUploadFileReturnsControlledBadRequest() throws Exception {
        mockMvc.perform(multipart("/file/upload"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_REQUIRED"))
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void uploadReturnsGeneratedId() throws Exception {
        when(fileUploadService.insert(any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "logo.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isString());
    }

    @Test
    void oversizedUploadIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "logo.png", "image/png", new byte[8192]);

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_TOO_LARGE"));
        verify(fileUploadService, never()).insert(any());
    }

    @Test
    void disallowedContentTypeIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "document.pdf", "application/pdf", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_TYPE_NOT_ALLOWED"));
        verify(fileUploadService, never()).insert(any());
    }

    @Test
    void samlMetadataXmlUploadIsAccepted() throws Exception {
        when(fileUploadService.insert(any())).thenReturn(true);
        String metadata = """
                <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata"
                    entityID="https://sp.example.test/metadata">
                  <SPSSODescriptor protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol"/>
                </EntityDescriptor>
                """;
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "metadata.xml", "application/xml",
                metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void malformedXmlUploadIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "metadata.xml", "application/xml",
                "<EntityDescriptor".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_CONTENT_INVALID"));
        verify(fileUploadService, never()).insert(any());
    }

    @Test
    void xmlUploadWithDoctypeIsRejected() throws Exception {
        String payload = """
                <!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <EntityDescriptor xmlns="urn:oasis:names:tc:SAML:2.0:metadata">&xxe;</EntityDescriptor>
                """;
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "metadata.xml", "text/xml",
                payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_CONTENT_INVALID"));
        verify(fileUploadService, never()).insert(any());
    }

    @Test
    void samlCertificatePemUploadIsAccepted() throws Exception {
        when(fileUploadService.insert(any())).thenReturn(true);
        byte[] certificate = new org.springframework.core.io.ClassPathResource(
                "cert/saml-trust-test.pem").getContentAsByteArray();
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "saml-trust.pem", "application/x-pem-file", certificate);

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void invalidCertificateContentIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "saml-trust.pem", "application/x-pem-file",
                "not a certificate".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_CONTENT_INVALID"));
        verify(fileUploadService, never()).insert(any());
    }

    @Test
    void uploadStampsTenantAndOwner() throws Exception {
        when(fileUploadService.insert(any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "logo.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/file/upload").file(file))
                .andExpect(status().isOk());

        ArgumentCaptor<FileUpload> captor = ArgumentCaptor.forClass(FileUpload.class);
        verify(fileUploadService).insert(captor.capture());
        assertThat(captor.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(captor.getValue().getCreatedBy()).isEqualTo("admin");
        assertThat(captor.getValue().getContentType()).isEqualTo("image/png");
    }
}
