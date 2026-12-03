package cn.tolim.brainid.communal.idempotent.aspect;

import cn.tolim.brainid.communal.idempotent.config.IdempotentProperties;
import cn.tolim.brainid.communal.idempotent.contract.Idempotent;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentKeyResolver;
import cn.tolim.brainid.communal.idempotent.store.InMemoryIdempotentStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotentInterceptorTest {

    private final IdempotentProperties properties = new IdempotentProperties();
    private final InMemoryIdempotentStore store = new InMemoryIdempotentStore();
    private final IdempotentInterceptor interceptor =
            new IdempotentInterceptor(store, properties, new IdempotentKeyResolver());

    @Test
    void rejectsSecondRequestWithSameKeyAndConfiguredMessage() throws Exception {
        HandlerMethod handler = handler("submitOrder", String.class);
        MockHttpServletRequest firstRequest = request("orderId", "A-1");
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();

        boolean firstAccepted = interceptor.preHandle(firstRequest, firstResponse, handler);
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        boolean secondAccepted = interceptor.preHandle(request("orderId", "A-1"), secondResponse, handler);

        assertThat(firstAccepted).isTrue();
        assertThat(secondAccepted).isFalse();
        assertThat(secondResponse.getStatus()).isEqualTo(409);
        assertThat(secondResponse.getContentAsString()).contains("请勿重复提交");
    }

    @Test
    void acceptsDifferentKeys() throws Exception {
        HandlerMethod handler = handler("submitOrder", String.class);

        assertThat(interceptor.preHandle(request("orderId", "A-1"), new MockHttpServletResponse(), handler))
                .isTrue();
        assertThat(interceptor.preHandle(request("orderId", "A-2"), new MockHttpServletResponse(), handler))
                .isTrue();
    }

    @Test
    void buildsSpelKeyFromRequestParameter() throws Exception {
        HandlerMethod handler = handler("submitOrder", String.class);

        interceptor.preHandle(request("orderId", "A-1"), new MockHttpServletResponse(), handler);

        assertThat(store.acquiredKeys()).containsExactly("brainid:idempotent:request:order:A-1");
    }

    @Test
    void usesCustomMessageFromAnnotation() throws Exception {
        HandlerMethod handler = handler("submitCustom", String.class);

        interceptor.preHandle(request("messageId", "M-1"), new MockHttpServletResponse(), handler);
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        boolean accepted = interceptor.preHandle(request("messageId", "M-1"), secondResponse, handler);

        assertThat(accepted).isFalse();
        assertThat(secondResponse.getStatus()).isEqualTo(409);
        assertThat(secondResponse.getContentAsString()).contains("重复订单");
    }

    @Test
    void generatesStableFallbackKeyFromMethodAndArguments() throws Exception {
        HandlerMethod handler = handler("submitDefault", String.class);

        interceptor.preHandle(request("value", "same"), new MockHttpServletResponse(), handler);
        boolean duplicateAccepted =
                interceptor.preHandle(request("value", "same"), new MockHttpServletResponse(), handler);
        boolean differentAccepted =
                interceptor.preHandle(request("value", "other"), new MockHttpServletResponse(), handler);

        assertThat(duplicateAccepted).isFalse();
        assertThat(differentAccepted).isTrue();
    }

    @Test
    void acceptsUnannotatedHandler() throws Exception {
        HandlerMethod handler = handler("plain", String.class);

        assertThat(interceptor.preHandle(request("value", "any"), new MockHttpServletResponse(), handler))
                .isTrue();
        assertThat(store.acquiredKeys()).isEmpty();
    }

    @Test
    void acceptsHandlerThatIsNotHandlerMethod() throws Exception {
        assertThat(interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), new Object()))
                .isTrue();
    }

    private HandlerMethod handler(String methodName, Class<?>... parameterTypes) throws NoSuchMethodException {
        Method method = TestController.class.getMethod(methodName, parameterTypes);
        return new HandlerMethod(new TestController(), method);
    }

    private MockHttpServletRequest request(String name, String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter(name, value);
        return request;
    }

    static class TestController {

        @Idempotent(key = "'order:' + #orderId", timeout = 60L)
        public void submitOrder(String orderId) {
        }

        @Idempotent(key = "'message:' + #messageId", message = "重复订单")
        public void submitCustom(String messageId) {
        }

        @Idempotent
        public void submitDefault(String value) {
        }

        public void plain(String value) {
        }
    }
}
