package cn.tolim.brainid.communal.web.xss;

import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

public final class XssRequestWrapper extends HttpServletRequestWrapper {

    private Map<String, String[]> escapedParameters;

    public XssRequestWrapper(HttpServletRequest request) {
        super(request);
    }

    @Override
    public String getParameter(String name) {
        String[] values = escapedParameters().get(name);
        return values == null ? null : values[0];
    }

    @Override
    public String[] getParameterValues(String name) {
        String[] values = escapedParameters().get(name);
        return values == null ? null : values.clone();
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        return escapedParameters();
    }

    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.enumeration(escapedParameters().keySet());
    }

    // escape lazily so a form body is parsed only when parameters are actually read
    private Map<String, String[]> escapedParameters() {
        if (escapedParameters == null) {
            escapedParameters = escape(super.getParameterMap());
        }
        return escapedParameters;
    }

    private static Map<String, String[]> escape(Map<String, String[]> parameters) {
        Map<String, String[]> escaped = new LinkedHashMap<>(parameters.size());
        parameters.forEach((name, values) -> escaped.put(name, escape(values)));
        return Collections.unmodifiableMap(escaped);
    }

    private static String[] escape(String[] values) {
        String[] escaped = new String[values.length];
        for (int index = 0; index < values.length; index++) {
            escaped[index] = HtmlMetacharacterEscaper.escape(values[index]);
        }
        return escaped;
    }
}