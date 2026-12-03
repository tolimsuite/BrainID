package cn.tolim.brainid.mgpt.file;

import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
                        new FileUploadApplicationService(fileUploadService)))
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .setCustomArgumentResolvers(resolver)
                .build();
    }

    @Test
    void missingUploadFileReturnsControlledBadRequest() throws Exception {
        mockMvc.perform(multipart("/file/upload/"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UPLOAD_FILE_REQUIRED"))
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void uploadReturnsGeneratedId() throws Exception {
        when(fileUploadService.insert(any())).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "uploadFile", "logo.png", "image/png", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/file/upload/").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isString());
    }
}
