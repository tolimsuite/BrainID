package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.exc.MismatchedInputException;

import java.util.List;
import java.util.Set;

final class AuthorizationCheckRequestDeserializer
        extends ValueDeserializer<AuthorizationCheckRequest> {

    private static final Set<String> ROOT_FIELDS =
            Set.of("mode", "includeProvenance", "requests");
    private static final Set<String> ITEM_FIELDS = Set.of("code", "data");
    private static final Set<String> DATA_FIELDS =
            Set.of("dataset", "action", "attributes");
    private static final Set<String> ATTRIBUTE_FIELDS = Set.of("name", "value");
    private static final Set<String> VALUE_FIELDS = Set.of("type", "value");

    @Override
    public AuthorizationCheckRequest deserialize(
            JsonParser parser, DeserializationContext context) throws JacksonException {
        JsonNode root = context.readTree(parser);
        validateRoot(parser, root);
        return context.readTreeAsValue(root, Payload.class).toRequest();
    }

    private void validateRoot(JsonParser parser, JsonNode root) throws JacksonException {
        requireObject(parser, root, "request");
        requireOnlyFields(parser, root, ROOT_FIELDS, "request");

        JsonNode requests = root.get("requests");
        if (requests == null || requests.isNull()) {
            return;
        }
        requireArray(parser, requests, "request.requests");
        for (JsonNode item : requests) {
            validateItem(parser, item);
        }
    }

    private void validateItem(JsonParser parser, JsonNode item) throws JacksonException {
        requireObject(parser, item, "request.requests[]");
        requireOnlyFields(parser, item, ITEM_FIELDS, "request.requests[]");

        JsonNode data = item.get("data");
        if (data == null || data.isNull()) {
            return;
        }
        requireObject(parser, data, "request.requests[].data");
        requireOnlyFields(parser, data, DATA_FIELDS, "request.requests[].data");

        JsonNode attributes = data.get("attributes");
        if (attributes == null || attributes.isNull()) {
            return;
        }
        requireArray(parser, attributes, "request.requests[].data.attributes");
        for (JsonNode attribute : attributes) {
            validateAttribute(parser, attribute);
        }
    }

    private void validateAttribute(JsonParser parser, JsonNode attribute)
            throws JacksonException {
        requireObject(parser, attribute, "request.requests[].data.attributes[]");
        requireOnlyFields(
                parser, attribute, ATTRIBUTE_FIELDS,
                "request.requests[].data.attributes[]");

        JsonNode value = attribute.get("value");
        if (value == null || value.isNull()) {
            return;
        }
        requireObject(parser, value, "request.requests[].data.attributes[].value");
        requireOnlyFields(
                parser, value, VALUE_FIELDS,
                "request.requests[].data.attributes[].value");
    }

    private void requireObject(JsonParser parser, JsonNode node, String path)
            throws JacksonException {
        if (!node.isObject()) {
            throw mismatch(parser, path + " must be an object");
        }
    }

    private void requireArray(JsonParser parser, JsonNode node, String path)
            throws JacksonException {
        if (!node.isArray()) {
            throw mismatch(parser, path + " must be an array");
        }
    }

    private void requireOnlyFields(
            JsonParser parser, JsonNode node, Set<String> allowed, String path)
            throws JacksonException {
        for (String field : node.propertyNames()) {
            if (!allowed.contains(field)) {
                throw mismatch(parser, path + " contains unknown field '" + field + "'");
            }
        }
    }

    private MismatchedInputException mismatch(JsonParser parser, String message) {
        return MismatchedInputException.from(
                parser, AuthorizationCheckRequest.class, message);
    }

    record Payload(
            DecisionMode mode,
            boolean includeProvenance,
            List<PayloadItem> requests) {

        AuthorizationCheckRequest toRequest() {
            return new AuthorizationCheckRequest(
                    mode,
                    includeProvenance,
                    requests == null
                            ? null
                            : requests.stream().map(PayloadItem::toRequest).toList());
        }
    }

    record PayloadItem(String code, PayloadData data) {

        AuthorizationItem toRequest() {
            return new AuthorizationItem(code, data == null ? null : data.toRequest());
        }
    }

    record PayloadData(
            String dataset,
            String action,
            List<PayloadAttribute> attributes) {

        DataRequest toRequest() {
            return new DataRequest(
                    dataset,
                    action,
                    attributes == null
                            ? null
                            : attributes.stream()
                                    .map(PayloadAttribute::toRequest)
                                    .toList());
        }
    }

    record PayloadAttribute(String name, PayloadValue value) {

        ResourceAttribute toRequest() {
            return new ResourceAttribute(
                    name,
                    value == null
                            ? null
                            : new AttributeValue(value.type(), value.value()));
        }
    }

    record PayloadValue(String type, String value) {
    }
}
