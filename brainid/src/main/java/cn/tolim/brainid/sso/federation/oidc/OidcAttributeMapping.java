package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public record OidcAttributeMapping(
        String username,
        String email,
        String displayName,
        String givenName,
        String familyName) {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> FIELDS =
            Set.of("username", "email", "displayName", "givenName", "familyName");
    private static final OidcAttributeMapping DEFAULT = new OidcAttributeMapping(
            "preferred_username", "email", "name", "given_name", "family_name");

    public static OidcAttributeMapping parse(String mapping) {
        if (StringUtils.isBlank(mapping)) {
            return DEFAULT;
        }
        JsonNode node;
        try {
            node = MAPPER.readTree(mapping);
        } catch (JsonProcessingException exception) {
            throw invalidMapping(exception);
        }
        if (node == null || !node.isObject()) {
            throw invalidMapping(null);
        }
        Map<String, String> values = new HashMap<>();
        values.put("username", DEFAULT.username());
        values.put("email", DEFAULT.email());
        values.put("displayName", DEFAULT.displayName());
        values.put("givenName", DEFAULT.givenName());
        values.put("familyName", DEFAULT.familyName());
        Iterator<Map.Entry<String, JsonNode>> fields = node.properties().iterator();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            if (!FIELDS.contains(field.getKey())
                    || !field.getValue().isTextual()
                    || field.getValue().asText().isBlank()) {
                throw invalidMapping(null);
            }
            values.put(field.getKey(), field.getValue().asText().trim());
        }
        return new OidcAttributeMapping(
                values.get("username"),
                values.get("email"),
                values.get("displayName"),
                values.get("givenName"),
                values.get("familyName"));
    }

    public FederatedIdentity map(Map<String, Object> claims) {
        String resolvedUsername = firstNonBlank(
                claim(claims, username), claim(claims, "email"), claim(claims, "sub"));
        if (resolvedUsername == null) {
            throw new ValidationException("OIDC_IDENTITY_INCOMPLETE",
                    "The upstream identity provider returned no usable account identifier");
        }
        return new FederatedIdentity(
                resolvedUsername,
                claim(claims, email),
                claim(claims, displayName),
                claim(claims, givenName),
                claim(claims, familyName));
    }

    private static String claim(Map<String, Object> claims, String name) {
        Object value = claims.get(name);
        if (value instanceof String text) {
            return StringUtils.trimToNull(text);
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private static ValidationException invalidMapping(Throwable cause) {
        String message = "The identity provider attribute mapping is invalid";
        return cause == null
                ? new ValidationException("OIDC_ATTRIBUTE_MAPPING_INVALID", message)
                : new ValidationException("OIDC_ATTRIBUTE_MAPPING_INVALID", message, cause);
    }
}