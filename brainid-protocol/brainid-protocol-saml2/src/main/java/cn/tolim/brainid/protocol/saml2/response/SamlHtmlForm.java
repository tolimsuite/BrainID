package cn.tolim.brainid.protocol.saml2.response;

import java.net.URI;
import java.util.Objects;
import java.util.Set;

public final class SamlHtmlForm {

    public static final String SAML_REQUEST = "SAMLRequest";
    public static final String SAML_RESPONSE = "SAMLResponse";

    private static final Set<String> MESSAGE_PARAMETERS = Set.of(SAML_REQUEST, SAML_RESPONSE);

    public static String post(URI action, String samlResponse, String relayState) {
        return post(action, SAML_RESPONSE, samlResponse, relayState);
    }

    public static String post(URI action, String messageParameter, String message, String relayState) {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(message, "message must not be null");
        if (!MESSAGE_PARAMETERS.contains(messageParameter)) {
            throw new IllegalArgumentException("unsupported SAML message parameter: " + messageParameter);
        }
        StringBuilder html = new StringBuilder(768);
        html.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\">")
                .append("<title>Signing in</title></head><body>")
                .append("<form method=\"post\" action=\"").append(escape(action.toString())).append("\">")
                .append("<input type=\"hidden\" name=\"").append(messageParameter).append("\" value=\"")
                .append(escape(message)).append("\">");
        if (relayState != null) {
            html.append("<input type=\"hidden\" name=\"RelayState\" value=\"")
                    .append(escape(relayState)).append("\">");
        }
        html.append("<noscript><button type=\"submit\">Continue</button></noscript></form>")
                .append("<script>document.forms[0].submit();</script></body></html>");
        return html.toString();
    }

    static String escape(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&#39;");
                default -> appendPrintable(escaped, character);
            }
        }
        return escaped.toString();
    }

    private static void appendPrintable(StringBuilder escaped, char character) {
        if (character >= 0x20 || character == '\n' || character == '\r' || character == '\t') {
            escaped.append(character);
        }
    }

    private SamlHtmlForm() {
    }
}