package cn.tolim.brainid.communal.idempotent.aspect;

import cn.tolim.brainid.communal.idempotent.config.IdempotentProperties;
import cn.tolim.brainid.communal.idempotent.contract.Idempotent;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentException;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentKeyResolver;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentType;
import cn.tolim.brainid.communal.idempotent.store.InMemoryIdempotentStore;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.*;

class IdempotentAspectTest {

    private final IdempotentProperties properties = new IdempotentProperties();
    private final InMemoryIdempotentStore store = new InMemoryIdempotentStore();
    private final IdempotentAspect aspect =
            new IdempotentAspect(store, properties, new IdempotentKeyResolver());

    @Test
    void rejectsDuplicateMqConsumption() {
        MessageConsumer consumer = proxy();

        consumer.consume("M-1");

        assertThatThrownBy(() -> consumer.consume("M-1"))
                .isInstanceOf(IdempotentException.class)
                .hasMessage("重复消费");
    }

    @Test
    void acceptsDifferentMqMessages() {
        MessageConsumer consumer = proxy();

        consumer.consume("M-1");

        assertThatCode(() -> consumer.consume("M-2")).doesNotThrowAnyException();
    }

    @Test
    void usesMqKeyPrefix() {
        MessageConsumer consumer = proxy();

        consumer.consume("M-1");

        assertThat(store.acquiredKeys()).containsExactly("brainid:idempotent:mq:M-1");
    }

    @Test
    void protectsRequestTypeWhenInvokedOutsideMvc() {
        RequestConsumer consumer = requestProxy();

        consumer.handle("R-1");

        assertThatThrownBy(() -> consumer.handle("R-1"))
                .isInstanceOf(IdempotentException.class)
                .hasMessage("请勿重复提交");
    }

    @Test
    void skipsRequestTypeAlreadyHandledByMvcInterceptor() throws Exception {
        RequestConsumer consumer = requestProxy();
        Method method = RequestConsumer.class.getMethod("handle", String.class);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(IdempotentInterceptor.handledAttribute(method), Boolean.TRUE);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            consumer.handle("R-1");
            assertThatCode(() -> consumer.handle("R-1")).doesNotThrowAnyException();
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
        assertThat(store.acquiredKeys()).isEmpty();
    }

    private MessageConsumer proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new MessageConsumer());
        factory.setProxyTargetClass(true);
        factory.addAspect(aspect);
        return factory.getProxy();
    }

    private RequestConsumer requestProxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new RequestConsumer());
        factory.setProxyTargetClass(true);
        factory.addAspect(aspect);
        return factory.getProxy();
    }

    static class MessageConsumer {

        @Idempotent(type = IdempotentType.MQ, key = "#messageId", message = "重复消费")
        public void consume(String messageId) {
        }
    }

    static class RequestConsumer {

        @Idempotent(key = "#requestId")
        public void handle(String requestId) {
        }
    }
}
