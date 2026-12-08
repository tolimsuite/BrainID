package cn.tolim.brainid.protocol.cas.web;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.web.xss.XssRequestWrapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class CasQueryParameterResolverTest {

    private final CasQueryParameterResolver resolver = new CasQueryParameterResolver();

    @Test
    void readsProtocolValuesFromTheRawQueryString() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("service", "https://app.example.com/callback?a=1&b=2");
        request.setQueryString("service=https%3A%2F%2Fapp.example.com%2Fcallback%3Fa%3D1%26b%3D2");
        HttpServletRequest escaped = new XssRequestWrapper(request);

        Object value = resolver.resolveArgument(
                serviceParameter(), null, new ServletWebRequest(escaped), null);

        assertThat(value).isEqualTo("https://app.example.com/callback?a=1&b=2");
        assertThat(escaped.getParameter("service")).isEqualTo("https://app.example.com/callback?a=1&amp;b=2");
    }

    @Test
    void returnsEmptyStringForParameterWithoutValue() {
        MockHttpServletRequest request = requestWithQuery("pgtUrl");

        Object value = resolver.resolveArgument(
                parameter(1), null, new ServletWebRequest(request), null);

        assertThat(value).isEqualTo("");
    }

    @Test
    void returnsNullForAbsentParameter() {
        MockHttpServletRequest request = requestWithQuery("ticket=ST-abc");

        Object value = resolver.resolveArgument(
                serviceParameter(), null, new ServletWebRequest(request), null);

        assertThat(value).isNull();
    }

    @Test
    void returnsNullForMissingQueryString() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        Object value = resolver.resolveArgument(
                serviceParameter(), null, new ServletWebRequest(request), null);

        assertThat(value).isNull();
    }

    @Test
    void returnsNullForMalformedPercentEncoding() {
        MockHttpServletRequest request = requestWithQuery("service=%zz");

        Object value = resolver.resolveArgument(
                serviceParameter(), null, new ServletWebRequest(request), null);

        assertThat(value).isNull();
    }

    private static MockHttpServletRequest requestWithQuery(String query) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setQueryString(query);
        return request;
    }

    private static MethodParameter serviceParameter() {
        return parameter(0);
    }

    private static MethodParameter parameter(int index) {
        try {
            return new MethodParameter(Handler.class.getDeclaredMethod("handle", String.class, String.class), index);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Handler {

        void handle(@CasQueryParameter("service") String service, @CasQueryParameter("pgtUrl") String pgtUrl) {
        }
    }
}