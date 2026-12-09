package cn.tolim.brainid.authentication.core.jackjson;

import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.node.MissingNode;

@SuppressWarnings("DuplicatedCode")
class OtpAuthenticationTokenDeserializer extends ValueDeserializer<OtpAuthentication> {

  @Override
  public OtpAuthentication deserialize(JsonParser parser, DeserializationContext context) {
    JsonNode jsonNode = context.readTree(parser);
    boolean authenticated = readJsonNode(jsonNode, "authenticated").asBoolean();
    String recipient = readJsonNode(jsonNode, "recipient").asText();
    String type = readJsonNode(jsonNode, "type").asText();
    Object principal = getPrincipal(context, readJsonNode(jsonNode, "principal"));
    List<GrantedAuthority> authorities =
        context.readTreeAsValue(
            readJsonNode(jsonNode, "authorities"),
            context.getTypeFactory().constructCollectionType(List.class, GrantedAuthority.class));
    OtpAuthentication authentication =
        (!authenticated)
            ? new OtpAuthentication(principal, recipient, type)
            : new OtpAuthentication(principal, recipient, type, authorities);
    JsonNode detailsNode = readJsonNode(jsonNode, "details");
    if (detailsNode.isNull() || detailsNode.isMissingNode()) {
      authentication.setDetails(null);
    } else {
      authentication.setDetails(context.readTreeAsValue(detailsNode, Object.class));
    }
    return authentication;
  }

  private Object getPrincipal(DeserializationContext context, JsonNode principalNode) {
    if (principalNode.isObject()) {
      return context.readTreeAsValue(principalNode, Object.class);
    }
    return principalNode.asText();
  }

  private JsonNode readJsonNode(JsonNode jsonNode, String field) {
    return jsonNode.has(field) ? jsonNode.get(field) : MissingNode.getInstance();
  }
}
