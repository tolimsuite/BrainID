package cn.tolim.brainid.communal.idempotent.contract;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotentKeyResolverTest {

    private final IdempotentKeyResolver resolver = new IdempotentKeyResolver();

    @Test
    void evaluatesSpelKeyWithNamedVariables() throws Exception {
        Method method = Sample.class.getMethod("byExpression", String.class, Integer.class);
        Idempotent idempotent = method.getAnnotation(Idempotent.class);

        String key = resolver.resolveKey(
                idempotent, method, Map.of("orderId", "A-1", "version", 2));

        assertThat(key).isEqualTo("order:A-1:2");
    }

    @Test
    void generatesStableFallbackKeyWhenExpressionIsEmpty() throws Exception {
        Method method = Sample.class.getMethod("fallback", String.class);
        Idempotent idempotent = method.getAnnotation(Idempotent.class);

        String first = resolver.resolveKey(idempotent, method, Map.of("value", "same"));
        String second = resolver.resolveKey(idempotent, method, Map.of("value", "same"));
        String different = resolver.resolveKey(idempotent, method, Map.of("value", "other"));

        assertThat(first).isEqualTo(second);
        assertThat(first).isNotEqualTo(different);
        assertThat(first).contains("fallback");
    }

    @Test
    void rejectsBlankExpressionResult() throws Exception {
        Method method = Sample.class.getMethod("blankResult", String.class);
        Idempotent idempotent = method.getAnnotation(Idempotent.class);

        assertThatThrownBy(() -> resolver.resolveKey(idempotent, method, Map.of("value", "x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void rejectsInvalidExpression() throws Exception {
        Method method = Sample.class.getMethod("invalidExpression", String.class);
        Idempotent idempotent = method.getAnnotation(Idempotent.class);

        assertThatThrownBy(() -> resolver.resolveKey(idempotent, method, Map.of("value", "x")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid idempotent key expression");
    }

    static class Sample {

        @Idempotent(key = "'order:' + #orderId + ':' + #version")
        public void byExpression(String orderId, Integer version) {
        }

        @Idempotent
        public void fallback(String value) {
        }

        @Idempotent(key = "'   '")
        public void blankResult(String value) {
        }

        @Idempotent(key = "'unclosed")
        public void invalidExpression(String value) {
        }
    }
}
