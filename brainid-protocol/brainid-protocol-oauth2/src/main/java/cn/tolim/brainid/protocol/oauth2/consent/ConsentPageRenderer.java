package cn.tolim.brainid.protocol.oauth2.consent;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.springframework.web.util.HtmlUtils;

public final class ConsentPageRenderer {

    private static final Map<String, String> SCOPE_DESCRIPTIONS = Map.of(
            "profile", "Your name, picture, and basic profile",
            "email", "Your email address",
            "phone", "Your phone number",
            "address", "Your postal address",
            "offline_access", "Access while you are not using the application");

    public String render(ConsentPageView view, String formAction, String state, String userCode) {
        requireText(formAction, "formAction");
        requireText(state, "state");
        String clientName = escape(view.clientName());
        String clientId = escape(view.clientId());
        String principalName = escape(view.principalName());
        String action = escape(formAction);
        String escapedState = escape(state);
        StringBuilder html = new StringBuilder(4096);
        html.append("<!DOCTYPE html>\n")
                .append("<html lang=\"en\">\n")
                .append("<head>\n")
                .append("<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>Authorization required</title>\n")
                .append("<style>\n")
                .append("*{box-sizing:border-box}\n")
                .append("body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;")
                .append("background:#f4f6f8;color:#1f2933;font-family:system-ui,-apple-system,sans-serif}\n")
                .append("main{width:100%;max-width:32rem;margin:1.5rem;padding:2rem;background:#fff;")
                .append("border-radius:0.75rem;box-shadow:0 0.5rem 2rem rgba(15,23,42,0.12)}\n")
                .append("h1{margin:0 0 0.75rem;font-size:1.5rem}\n")
                .append("p{line-height:1.5}\n")
                .append(".notice{padding:0.75rem 1rem;background:#fff7e6;border:1px solid #f0c36d;border-radius:0.5rem}\n")
                .append("fieldset{margin:1.25rem 0;padding:0;border:0}\n")
                .append("legend{padding:0;font-weight:600}\n")
                .append(".scope{display:flex;gap:0.5rem;align-items:flex-start;padding:0.4rem 0}\n")
                .append(".scope input{margin-top:0.2rem}\n")
                .append(".scope small{display:block;color:#52606d}\n")
                .append("button{width:100%;padding:0.75rem 1rem;border:0;border-radius:0.5rem;font-size:1rem;cursor:pointer}\n")
                .append(".allow{background:#0b5fff;color:#fff}\n")
                .append(".deny{margin-top:0.75rem;background:#e4e7eb;color:#1f2933}\n")
                .append("button:focus-visible{outline:3px solid #0b5fff;outline-offset:2px}\n")
                .append(".hint{margin-top:1rem;color:#52606d;font-size:0.875rem}\n")
                .append("</style>\n")
                .append("</head>\n")
                .append("<body>\n")
                .append("<main>\n")
                .append("<h1>Authorization required</h1>\n")
                .append("<p><strong>").append(clientName).append("</strong> wants to access your account <strong>")
                .append(principalName).append("</strong>.</p>\n");
        if (userCode != null) {
            html.append("<p class=\"notice\">Confirm that the code <strong>")
                    .append(escape(userCode))
                    .append("</strong> matches the one shown on your device.</p>\n");
        }
        html.append("<form method=\"post\" action=\"").append(action).append("\">\n")
                .append("<input type=\"hidden\" name=\"client_id\" value=\"").append(clientId).append("\">\n")
                .append("<input type=\"hidden\" name=\"state\" value=\"").append(escapedState).append("\">\n");
        if (userCode != null) {
            html.append("<input type=\"hidden\" name=\"user_code\" value=\"").append(escape(userCode)).append("\">\n");
        }
        if (view.openidRequested()) {
            html.append("<input type=\"hidden\" name=\"scope\" value=\"openid\">\n");
        }
        html.append("<fieldset>\n<legend>Requested permissions</legend>\n");
        if (view.openidRequested()) {
            html.append("<div class=\"scope\"><input id=\"scope-openid\" type=\"checkbox\" checked disabled>")
                    .append("<label for=\"scope-openid\">Sign you in<small>openid</small></label></div>\n");
        }
        for (int index = 0; index < view.grantedScopes().size(); index++) {
            String scope = view.grantedScopes().get(index);
            String id = "scope-granted-" + index;
            html.append("<div class=\"scope\"><input id=\"").append(id)
                    .append("\" type=\"checkbox\" checked disabled><label for=\"").append(id).append("\">")
                    .append(escape(scope)).append("<small>Already granted</small></label></div>\n");
        }
        for (int index = 0; index < view.newScopes().size(); index++) {
            String scope = view.newScopes().get(index);
            String id = "scope-" + index;
            html.append("<div class=\"scope\"><input id=\"").append(id)
                    .append("\" type=\"checkbox\" name=\"scope\" value=\"").append(escape(scope))
                    .append("\" checked><label for=\"").append(id).append("\">")
                    .append(escape(scope));
            String description = SCOPE_DESCRIPTIONS.get(scope);
            if (description != null) {
                html.append("<small>").append(escape(description)).append("</small>");
            }
            html.append("</label></div>\n");
        }
        if (!view.openidRequested() && view.grantedScopes().isEmpty() && view.newScopes().isEmpty()) {
            html.append("<p>No permissions are requested.</p>\n");
        }
        html.append("</fieldset>\n")
                .append("<button class=\"allow\" type=\"submit\">Allow selected permissions</button>\n")
                .append("</form>\n")
                .append("<form method=\"post\" action=\"").append(action).append("\">\n")
                .append("<input type=\"hidden\" name=\"client_id\" value=\"").append(clientId).append("\">\n")
                .append("<input type=\"hidden\" name=\"state\" value=\"").append(escapedState).append("\">\n");
        if (userCode != null) {
            html.append("<input type=\"hidden\" name=\"user_code\" value=\"").append(escape(userCode)).append("\">\n");
        }
        html.append("<button class=\"deny\" type=\"submit\">Deny</button>\n")
                .append("</form>\n")
                .append("<p class=\"hint\">If you deny, no information is shared with the application.</p>\n")
                .append("</main>\n")
                .append("</body>\n")
                .append("</html>\n");
        return html.toString();
    }

    private static String escape(String value) {
        return HtmlUtils.htmlEscape(value, StandardCharsets.UTF_8.name());
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}