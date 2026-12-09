package cn.tolim.brainid.protocol.oidc;

import static org.springframework.security.oauth2.server.authorization.OAuth2Authorization.Token;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.node.MissingNode;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public class OAuth2AuthorizationDeserializer extends ValueDeserializer<OAuth2Authorization> {

  private static final TypeReference<Set<String>> SET_TYPE_REFERENCE = new TypeReference<>() {};

  private static final TypeReference<Map<String, Object>> ATTRIBUTES_REFERENCE =
      new TypeReference<>() {};

  private static final TypeReference<Map<String, Token<OAuth2Token>>> OAUTH2_TOKEN_REFERENCE =
      new TypeReference<>() {};

  private static final TypeReference<AuthorizationGrantType> GRANT_TYPE_TYPE_REFERENCE =
      new TypeReference<>() {};

  @Override
  public OAuth2Authorization deserialize(
      JsonParser parser, DeserializationContext deserializationContext) {
    JsonNode jsonNode = deserializationContext.readTree(parser);
    Set<String> authorizedScopes =
        deserializationContext.readTreeAsValue(
            jsonNode.get("authorizedScopes"),
            deserializationContext.getTypeFactory().constructType(SET_TYPE_REFERENCE));
    Map<String, Object> attributes =
        deserializationContext.readTreeAsValue(
            jsonNode.get("attributes"),
            deserializationContext.getTypeFactory().constructType(ATTRIBUTES_REFERENCE));
    Map<String, Token<OAuth2Token>> tokens =
        deserializationContext.readTreeAsValue(
            jsonNode.get("tokens"),
            deserializationContext.getTypeFactory().constructType(OAUTH2_TOKEN_REFERENCE));
    AuthorizationGrantType grantType =
        deserializationContext.readTreeAsValue(
            jsonNode.get("authorizationGrantType"),
            deserializationContext.getTypeFactory().constructType(GRANT_TYPE_TYPE_REFERENCE));

    String id = readJsonNode(jsonNode, "id").asText();
    String registeredClientId = readJsonNode(jsonNode, "registeredClientId").asText();
    String principalName = readJsonNode(jsonNode, "principalName").asText();
    OAuth2Authorization.Builder builder =
        new AuthorizationBuilder(registeredClientId)
            .id(id)
            .principalName(principalName)
            .authorizationGrantType(grantType)
            .authorizedScopes(authorizedScopes)
            .attributes(map -> map.putAll(attributes));

    Optional.ofNullable(tokens.get(OAuth2AuthorizationCode.class.getName()))
        .ifPresent(token -> addToken(token, builder));
    Optional.ofNullable(tokens.get(OAuth2AccessToken.class.getName()))
        .ifPresent(token -> addToken(token, builder));
    Optional.ofNullable(tokens.get(OAuth2RefreshToken.class.getName()))
        .ifPresent(token -> addToken(token, builder));
    Optional.ofNullable(tokens.get(OidcIdToken.class.getName()))
        .ifPresent(token -> addToken(token, builder));
    return builder.build();
  }

  private static final class AuthorizationBuilder extends OAuth2Authorization.Builder {
    AuthorizationBuilder(String registeredClientId) {
      super(registeredClientId);
    }
  }

  private void addToken(Token<OAuth2Token> token, OAuth2Authorization.Builder builder) {
    builder.token(token.getToken(), map -> map.putAll(token.getMetadata()));
  }

  private JsonNode readJsonNode(JsonNode jsonNode, String field) {
    return jsonNode.has(field) ? jsonNode.get(field) : MissingNode.getInstance();
  }
}
