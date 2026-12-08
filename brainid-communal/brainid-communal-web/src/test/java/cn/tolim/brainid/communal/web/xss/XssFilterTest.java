package cn.tolim.brainid.communal.web.xss;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class XssFilterTest {

    private final XssFilter filter = new XssFilter();

    @Test
    void escapesMarkupInQueryParameters() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addParameter("q", "<script>alert('x')</script>");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameter("q")).isEqualTo("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;");
        assertThat(request.getParameter("q")).isEqualTo("<script>alert('x')</script>");
    }

    @Test
    void escapesMarkupInFormParameters() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/probe");
        request.setContentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
        request.addParameter("name", "<img src=x onerror=\"alert(1)\">");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameter("name"))
                .isEqualTo("&lt;img src=x onerror=&quot;alert(1)&quot;&gt;");
    }

    @Test
    void escapesEveryValueOfARepeatedParameter() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addParameter("tag", "<b>");
        request.addParameter("tag", "\"two\"");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameterValues("tag")).containsExactly("&lt;b&gt;", "&quot;two&quot;");
    }

    @Test
    void exposesEscapedParameterMapAndNames() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addParameter("raw", "<i>");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameterMap().get("raw")).containsExactly("&lt;i&gt;");
        assertThat(Collections.list(seen.get().getParameterNames())).containsExactly("raw");
    }

    @Test
    void doesNotDoubleEscapeAlreadyEscapedValues() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addParameter("q", "&lt;b&gt; &amp; &#39;");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameter("q")).isEqualTo("&lt;b&gt; &amp; &#39;");
    }

    @Test
    void doesNotEscapeHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/probe");
        request.addHeader("X-Note", "<b>keep</b>");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getHeader("X-Note")).isEqualTo("<b>keep</b>");
    }

    @Test
    void doesNotAlterRequestBody() throws Exception {
        byte[] body = "{\"name\":\"<b>\"}".getBytes(StandardCharsets.UTF_8);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/probe");
        request.setContentType(MediaType.APPLICATION_JSON_VALUE);
        request.setContent(body);
        AtomicReference<byte[]> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> seen.set(((HttpServletRequest) req).getInputStream().readAllBytes()));

        assertThat(seen.get()).isEqualTo(body);
        assertThat(request.getParameterMap()).isEmpty();
    }

    @Test
    void skipsMultipartRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/probe");
        request.setContentType(MediaType.MULTIPART_FORM_DATA_VALUE + "; boundary=probe");
        request.addParameter("name", "<b>");
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get()).isSameAs(request);
        assertThat(seen.get().getParameter("name")).isEqualTo("<b>");
    }

    @Test
    void returnsNullForAbsentParameter() throws Exception {
        AtomicReference<HttpServletRequest> seen = new AtomicReference<>();

        filter.doFilter(new MockHttpServletRequest("GET", "/probe"), new MockHttpServletResponse(),
                (req, res) -> seen.set((HttpServletRequest) req));

        assertThat(seen.get().getParameter("absent")).isNull();
        assertThat(seen.get().getParameterValues("absent")).isNull();
    }
}