package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.ApiExceptionHandler;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

abstract class ApplicationContractTestSupport {

    static UserInfo currentUser() {
        UserInfo user = new UserInfo("admin");
        user.setId("user-1");
        user.setInstId("inst-1");
        return user;
    }

    static MockMvc mockMvc(Object... controllers) {
        return MockMvcBuilders.standaloneSetup(controllers)
                .setCustomArgumentResolvers(new FixedCurrentUserResolver())
                .setControllerAdvice(new ApiExceptionHandler("/problems"))
                .build();
    }

    private static final class FixedCurrentUserResolver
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
            return currentUser();
        }
    }
}
