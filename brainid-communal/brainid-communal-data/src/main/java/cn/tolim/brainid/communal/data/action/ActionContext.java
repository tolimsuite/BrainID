package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ActionContext(
        Map<String, Object> user,
        Map<String, Object> app,
        Map<String, Object> session,
        Map<String, Object> claims) {

    public Map<String, Object> root() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("user", user);
        root.put("app", app);
        root.put("session", session);
        root.put("claims", claims);
        return root;
    }

    public static Map<String, Object> userAttributes(UserInfo user) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        Map<String, String> extendedAttributes = user.getExtraAttributeMap();
        if (extendedAttributes != null) {
            attributes.putAll(extendedAttributes);
        }
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("id", user.getId());
        values.put("username", user.getUsername());
        values.put("displayName", user.getDisplayName());
        values.put("email", user.getEmail());
        values.put("mobile", user.getMobile());
        values.put("orgId", user.getOrgId());
        values.put("instId", user.getInstId());
        values.put("authnType", user.getAuthnType());
        values.put("attributes", attributes);
        return values;
    }

    public static Map<String, Object> applicationAttributes(String id, String name,
                                                            String protocol, String orgId) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("id", id);
        values.put("name", name);
        values.put("protocol", protocol);
        values.put("orgId", orgId);
        return values;
    }

    // OAuth client details and app rows are separate tables, so a client can exist without an app row.
    public static Map<String, Object> applicationAttributes(String id, Apps app, String protocol) {
        return applicationAttributes(id,
                app == null ? null : app.getAppName(),
                protocol,
                app == null ? null : app.getOrgId());
    }

    public static Map<String, Object> sessionAttributes(String instId, String clientId,
                                                        Collection<String> scopes) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("instId", instId);
        values.put("clientId", clientId);
        values.put("scopes", scopes == null ? List.of() : List.copyOf(scopes));
        return values;
    }
}