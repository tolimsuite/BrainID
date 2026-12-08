package cn.tolim.brainid.communal.web.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.concurrent.atomic.AtomicReference;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.logger.keys.MdcKeys;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestContextFilterTest {

    private final RequestContextFilter filter = new RequestContextFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void usesTraceparentTraceId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addHeader("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
        AtomicReference<RequestContext> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(RequestContexts.require()));

        assertThat(seen.get().traceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void usesRequestIdHeaderWhenValid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addHeader("X-Request-Id", "4bf92f3577b34da6a3ce929d0e0e4736");
        AtomicReference<RequestContext> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(RequestContexts.require()));

        assertThat(seen.get().traceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void generatesTraceIdWhenHeadersAreMissing() throws Exception {
        AtomicReference<RequestContext> seen = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest("GET", "/probe"), new MockHttpServletResponse(),
                (req, res) -> seen.set(RequestContexts.require()));

        assertThat(seen.get().traceId()).matches("[0-9a-f]{32}");
    }

    @Test
    void resolvesClientIpFromForwardedFor() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addHeader("X-Forwarded-For", "203.0.113.7, 10.0.0.1");
        AtomicReference<RequestContext> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(RequestContexts.require()));

        assertThat(seen.get().clientIp()).isEqualTo("203.0.113.7");
    }

    @Test
    void fallsBackToRemoteAddress() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.setRemoteAddr("198.51.100.9");
        AtomicReference<RequestContext> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(RequestContexts.require()));

        assertThat(seen.get().clientIp()).isEqualTo("198.51.100.9");
    }

    @Test
    void bindsMdcDuringChainAndClearsAfterwards() throws Exception {
        AtomicReference<String> mdcTraceId = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest("GET", "/probe"), new MockHttpServletResponse(),
                (req, res) -> mdcTraceId.set(MDC.get(MdcKeys.TRACE_ID)));

        assertThat(mdcTraceId.get()).matches("[0-9a-f]{32}");
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void writesResolvedTraceIdToResponseHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addHeader("X-Request-Id", "4bf92f3577b34da6a3ce929d0e0e4736");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seenTraceId = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seenTraceId.set(RequestContexts.require().traceId()));

        assertThat(response.getHeader("X-Request-Id")).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(response.getHeader("X-Request-Id")).isEqualTo(seenTraceId.get());
    }

    @Test
    void writesGeneratedTraceIdToResponseHeader() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest("GET", "/probe"), response, (req, res) -> {
        });

        assertThat(response.getHeader("X-Request-Id")).matches("[0-9a-f]{32}");
    }

    @Test
    void propagatesServletExceptionAndReleasesScopes() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        ServletException failure = new ServletException("downstream failed");

        assertThatExceptionOfType(ServletException.class)
                .isThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/probe"), response,
                        (req, res) -> {
                            throw failure;
                        }))
                .isSameAs(failure);

        assertThat(response.getHeader("X-Request-Id")).matches("[0-9a-f]{32}");
        assertThat(RequestContexts.current()).isEmpty();
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
    }

    @Test
    void wrapsUnexpectedChainFailureAndReleasesScopes() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatExceptionOfType(ServletException.class)
                .isThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/probe"), response,
                        (req, res) -> {
                            throw new IllegalStateException("chain exploded");
                        }))
                .withMessage("request filter failed")
                .withCauseInstanceOf(IllegalStateException.class);

        assertThat(response.getHeader("X-Request-Id")).matches("[0-9a-f]{32}");
        assertThat(RequestContexts.current()).isEmpty();
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
    }

    @Test
    void restoresPreviousMdcValuesAfterChainFailure() {
        MDC.put(MdcKeys.TRACE_ID, "previous-trace");

        assertThatExceptionOfType(ServletException.class)
                .isThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/probe"),
                        new MockHttpServletResponse(), (req, res) -> {
                            throw new ServletException("downstream failed");
                        }));

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("previous-trace");
    }
}