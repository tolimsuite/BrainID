package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.crypto.XmlSecurity;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import java.util.LinkedHashMap;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** CAS 2.0/3.0 protocol implementation (p3/serviceValidate). */
public class CasProtocol implements Protocol {
    @Override
    public ProtocolType type() {
        return ProtocolType.CAS;
    }

    @Override
    public LoginStartResult startLogin(ProtocolContext context, String redirectAfter) {
        Config config = context.getConfig();
        String state = Crypto.randomToken(32);
        long now = context.now();
        context.savePending(new PendingLogin(
                state, null, null, "/", now, now + config.getPendingLoginTtlSeconds(),
                null, Crypto.sha256Hex(state)));
        String service = config.getCasServiceUrl();
        String url = config.getUnifiedLoginEndpoint() + "?service=" + UrlCodec.encode(service);
        return new LoginStartResult(url, state);
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                                     String loginStateCookie) {
        Map<String, String> input = params == null ? Map.of() : params;
        String ticket = input.get("ticket");
        if (ticket == null || ticket.trim().isEmpty()) {
            throw new InvalidRequest("missing ticket");
        }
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
        String service = config.getCasServiceUrl();
        String url = config.getAuthInternalBaseUrl() + "/connect/" + config.getAppCode()
                + "/cas/p3/serviceValidate?service=" + UrlCodec.encode(service)
                + "&ticket=" + UrlCodec.encode(ticket);
        HttpSupport.Result response;
        try {
            response = context.getHttp().get(url, Map.of("Accept", "application/xml"));
        } catch (HttpSupport.TransportException e) {
            throw new ServerError("CAS serviceValidate request failed");
        }
        if (!response.isSuccessful()) {
            throw new ServerError("CAS serviceValidate returned HTTP " + response.status());
        }
        Document document;
        try {
            document = XmlSecurity.parseXml(response.text());
        } catch (XmlSecurity.XmlException e) {
            throw new InvalidToken("invalid CAS response XML");
        }
        Element root = document.getDocumentElement();
        if (root == null || !"serviceResponse".equals(XmlSecurity.localName(root))) {
            throw new InvalidToken("invalid CAS response");
        }
        Element failure = directChildByLocalName(root, "authenticationFailure");
        if (failure != null) {
            throw new InvalidToken("CAS authentication failed");
        }
        Element success = directChildByLocalName(root, "authenticationSuccess");
        if (success == null) {
            throw new InvalidToken("CAS authentication failed");
        }
        Element userElement = directChildByLocalName(success, "user");
        String casUser = userElement == null ? "" : XmlSecurity.trimmedText(userElement);
        Map<String, String> attributes = new LinkedHashMap<>();
        Element attributesElement = directChildByLocalName(success, "attributes");
        if (attributesElement != null) {
            for (Element child : XmlSecurity.directChildren(attributesElement, null, null)) {
                String name = XmlSecurity.localName(child);
                attributes.put(name, XmlSecurity.trimmedText(child));
            }
        }
        String userId = attributes.get("userId");
        String subject = userId != null && !userId.trim().isEmpty() ? userId.trim() : casUser;
        if (subject == null || subject.isEmpty()) {
            throw new InvalidToken("CAS response missing user");
        }
        String usernameAttr = attributes.get("username");
        String username = usernameAttr != null && !usernameAttr.trim().isEmpty()
                ? usernameAttr.trim() : casUser;
        Map<String, Object> claims = new LinkedHashMap<>(attributes);
        claims.put("sub", subject);
        claims.put("username", username);
        claims.put("preferred_username", username);
        claims.put("cas_user", casUser);
        if (attributes.containsKey("displayName")) {
            String displayName = attributes.get("displayName");
            if (displayName != null && !displayName.isEmpty()) {
                claims.put("name", displayName);
            }
        }
        if (attributes.containsKey("email")) {
            claims.put("email", attributes.get("email"));
        }
        if (attributes.containsKey("phone")) {
            claims.put("phone", attributes.get("phone"));
        }
        Session session = context.createAndSaveSession(subject, null, "", "", null, claims);
        return new AuthResult(session, redirectAfter);
    }

    private static Element directChildByLocalName(Element parent, String localName) {
        for (org.w3c.dom.Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(XmlSecurity.localName(element))) {
                return element;
            }
        }
        return null;
    }
}
