package cn.tolim.brainid.protocol.scim.patch;

import tools.jackson.databind.JsonNode;

public record ScimPatchInput(String op, String path, JsonNode value) {
}