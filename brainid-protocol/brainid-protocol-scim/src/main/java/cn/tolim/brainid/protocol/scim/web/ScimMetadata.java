package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;

public final class ScimMetadata {

    private static final String SCHEMA_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:Schema";
    private static final String SERVICE_PROVIDER_CONFIG_SCHEMA =
            "urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig";
    private static final String RESOURCE_TYPE_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:ResourceType";
    private static final String USER_RESOURCE_TYPE = "User";
    private static final String GROUP_RESOURCE_TYPE = "Group";

    public static ScimServiceProviderConfig serviceProviderConfig() {
        return new ScimServiceProviderConfig(
                List.of(SERVICE_PROVIDER_CONFIG_SCHEMA),
                null,
                new ScimServiceProviderConfig.Patch(true),
                new ScimServiceProviderConfig.Bulk(false, 0, 0),
                new ScimServiceProviderConfig.Filter(true, ScimPage.MAX_COUNT),
                new ScimServiceProviderConfig.ChangePassword(false),
                new ScimServiceProviderConfig.Sort(false),
                new ScimServiceProviderConfig.Etag(true),
                List.of(new ScimServiceProviderConfig.AuthenticationScheme(
                        "oauthbearertoken",
                        "OAuth Bearer Token",
                        "A personal access token carrying the scim scope",
                        null,
                        true)));
    }

    public static ScimListResponse<ScimResourceType> resourceTypes() {
        List<ScimResourceType> resourceTypes = List.of(
                new ScimResourceType(
                        List.of(RESOURCE_TYPE_SCHEMA),
                        USER_RESOURCE_TYPE,
                        USER_RESOURCE_TYPE,
                        ApiVersion.path("scim/v2/Users"),
                        "Tenant users provisioned by the management platform",
                        ScimUserMapping.USER_SCHEMA,
                        List.of(),
                        metadataMeta("scim/v2/ResourceTypes/" + USER_RESOURCE_TYPE, "ResourceType")),
                new ScimResourceType(
                        List.of(RESOURCE_TYPE_SCHEMA),
                        GROUP_RESOURCE_TYPE,
                        GROUP_RESOURCE_TYPE,
                        ApiVersion.path("scim/v2/Groups"),
                        "Tenant groups backed by organization units",
                        ScimGroupMapping.GROUP_SCHEMA,
                        List.of(),
                        metadataMeta("scim/v2/ResourceTypes/" + GROUP_RESOURCE_TYPE, "ResourceType")));
        return ScimListResponse.of(resourceTypes, resourceTypes.size(), ScimPage.DEFAULT_START_INDEX);
    }

    public static ScimListResponse<ScimSchema> schemas() {
        List<ScimSchema> schemas = List.of(userSchema(), groupSchema());
        return ScimListResponse.of(schemas, schemas.size(), ScimPage.DEFAULT_START_INDEX);
    }

    private static ScimSchema userSchema() {
        return new ScimSchema(
                List.of(SCHEMA_SCHEMA),
                ScimUserMapping.USER_SCHEMA,
                USER_RESOURCE_TYPE,
                "User resources managed by the unified authentication center",
                List.of(
                        attribute("userName", "string", false,
                                "The login name of the user, unique within the tenant",
                                true, false, "readWrite", "default", "server", null),
                        attribute("displayName", "string", false,
                                "The human-readable name of the user",
                                false, false, "readWrite", "default", "none", null),
                        attribute("externalId", "string", false,
                                "The identifier assigned by the provisioning client",
                                false, false, "readWrite", "default", "none", null),
                        attribute("active", "boolean", false,
                                "Whether the user is administratively active",
                                false, false, "readWrite", "default", "none", null)),
                schemaMeta(ScimUserMapping.USER_SCHEMA));
    }

    private static ScimSchema groupSchema() {
        return new ScimSchema(
                List.of(SCHEMA_SCHEMA),
                ScimGroupMapping.GROUP_SCHEMA,
                GROUP_RESOURCE_TYPE,
                "Group resources backed by organization units",
                List.of(
                        attribute("displayName", "string", false,
                                "The human-readable name of the group",
                                true, false, "readWrite", "default", "none", null),
                        attribute("members", "complex", true,
                                "The users that belong to the group",
                                false, false, "readWrite", "default", "none",
                                List.of(
                                        attribute("value", "string", false,
                                                "The id of the user",
                                                true, true, "immutable", "default", "none", null),
                                        attribute("display", "string", false,
                                                "The display name of the user",
                                                false, false, "readOnly", "default", "none", null),
                                        attribute("type", "string", false,
                                                "The type of the member, always User",
                                                false, true, "readOnly", "default", "none", null)))),
                schemaMeta(ScimGroupMapping.GROUP_SCHEMA));
    }

    private static ScimSchemaAttribute attribute(
            String name,
            String type,
            boolean multiValued,
            String description,
            boolean required,
            boolean caseExact,
            String mutability,
            String returned,
            String uniqueness,
            List<ScimSchemaAttribute> subAttributes) {
        return new ScimSchemaAttribute(
                name, type, multiValued, description, required, caseExact, mutability, returned, uniqueness,
                subAttributes);
    }

    private static ScimMeta schemaMeta(String schemaId) {
        return metadataMeta("scim/v2/Schemas/" + schemaId, "Schema");
    }

    private static ScimMeta metadataMeta(String relativePath, String resourceType) {
        return new ScimMeta(null, null, ApiVersion.path(relativePath), resourceType, null);
    }

    private ScimMetadata() {
    }
}