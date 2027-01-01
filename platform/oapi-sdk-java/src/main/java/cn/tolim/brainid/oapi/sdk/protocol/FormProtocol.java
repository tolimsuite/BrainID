package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import java.util.LinkedHashMap;
import java.util.Map;

/** BrainID Form protocol (auto-submitted credential form). */
public class FormProtocol implements Protocol {
    @Override
    public ProtocolType type() {
        return ProtocolType.FORM;
    }

    @Override
    public LoginStartResult startLogin(ProtocolContext context, String redirectAfter) {
        Config config = context.getConfig();
        String state = Crypto.randomToken(32);
        long now = context.now();
        context.savePending(new PendingLogin(
                state, null, null, "/", now, now + config.getPendingLoginTtlSeconds(),
                null, Crypto.sha256Hex(state)));
        return new LoginStartResult(config.getUnifiedLoginEndpoint(), state);
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                                     String loginStateCookie) {
        Map<String, String> input = params == null ? Map.of() : params;
        Config config = context.getConfig();
        String cookieHash = ProtocolSupport.pendingCookieHash(loginStateCookie);
        if (cookieHash == null) {
            throw new InvalidRequest("missing login state cookie");
        }
        PendingLogin pending = context.consumePendingByStateCookieHash(cookieHash);
        if (pending == null || pending.getExpiresAt() <= context.now()) {
            throw new InvalidRequest("missing or expired login state");
        }
        String redirectAfter = pending.getRedirectAfter() == null || pending.getRedirectAfter().isEmpty()
                ? "/" : pending.getRedirectAfter();
        String usernameField = config.getFormUsernameField();
        String passwordField = config.getFormPasswordField();
        String usernameRaw = input.get(usernameField);
        String username = usernameRaw == null ? null : usernameRaw.trim();
        if (username == null || username.isEmpty() || usernameField.equals(passwordField)) {
            throw new InvalidRequest("missing username");
        }
        String subjectValue = username;
        String subjectField = config.getFormSubjectField();
        if (subjectField != null && !subjectField.isEmpty() && !subjectField.equals(passwordField)) {
            String candidate = input.get(subjectField);
            if (candidate != null && !candidate.trim().isEmpty()) {
                subjectValue = candidate;
            }
        }
        Map<String, Object> claims = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : input.entrySet()) {
            if (entry.getKey() == null || entry.getKey().equals(passwordField)) {
                continue;
            }
            claims.put(entry.getKey(), entry.getValue());
        }
        claims.remove(passwordField);
        claims.put("sub", subjectValue);
        claims.put("username", username);
        Session session = context.createAndSaveSession(subjectValue, null, "", "", null, claims);
        return new AuthResult(session, redirectAfter);
    }
}
