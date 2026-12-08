package cn.tolim.brainid.protocol.scim.web;

import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.protocol.scim.error.ScimException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

// RFC 7644 section 3.1: request bodies carry application/scim+json; plain JSON is also accepted.
public final class ScimRequestMediaTypeInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH");
    private static final String JSON_TYPE = "application";
    private static final Set<String> JSON_SUBTYPES = Set.of("json", "scim+json");

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!WRITE_METHODS.contains(request.getMethod().toUpperCase(Locale.ROOT))) {
            return true;
        }
        if (acceptsJson(request.getContentType())) {
            return true;
        }
        throw ScimException.unsupportedMediaType(
                "the request content type must be application/scim+json or application/json");
    }

    private static boolean acceptsJson(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(contentType);
        } catch (InvalidMediaTypeException e) {
            return false;
        }
        return JSON_TYPE.equalsIgnoreCase(mediaType.getType())
                && JSON_SUBTYPES.contains(mediaType.getSubtype().toLowerCase(Locale.ROOT));
    }
}