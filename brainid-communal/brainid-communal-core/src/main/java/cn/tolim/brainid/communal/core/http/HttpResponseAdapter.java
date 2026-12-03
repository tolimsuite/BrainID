package cn.tolim.brainid.communal.core.http;

import cn.tolim.brainid.communal.core.constant.web.ContentType;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class HttpResponseAdapter {

    private static final Logger _logger = LoggerFactory.getLogger(HttpResponseAdapter.class);

    public void setContentType(
            HttpServletResponse response,
            String format) {

        if (format == null || "".equalsIgnoreCase(format) || format.equalsIgnoreCase(HttpResponseConstants.FORMAT_TYPE.XML)) {
            response.setContentType(ContentType.APPLICATION_XML_UTF8);
        } else {
            response.setContentType(ContentType.APPLICATION_JSON_UTF8);
        }
    }

    public void write(HttpServletResponse response, String content, String format) {

        setContentType(response, format);

        response.setDateHeader("Expires", 0);
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.addHeader("Cache-Control", "post-check=0, pre-check=0");

        try (ServletOutputStream out = response.getOutputStream()) {
            out.write(content.getBytes());
            out.flush();
        } catch (IOException e) {
            _logger.error("Failed to write HTTP response content", e);
            throw new IllegalStateException("Failed to write HTTP response content", e);
        }
    }

}
