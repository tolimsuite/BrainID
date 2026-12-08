package cn.tolim.brainid.protocol.scim.web;

import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.core.tenant.context.TenantHeaderResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class ScimMetadataController {

    private static final String AUTHORIZATION = HttpHeaders.AUTHORIZATION;
    private static final String TENANT = TenantHeaderResolver.HEADER_NAME;

    private final ScimAuthenticator authenticator;

    public ScimMetadataController(ScimAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @GetMapping("/ServiceProviderConfig")
    public ScimServiceProviderConfig serviceProviderConfig(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader) {
        authenticator.authenticate(authorization, tenantHeader);
        return ScimMetadata.serviceProviderConfig();
    }

    @GetMapping("/ResourceTypes")
    public ScimListResponse<ScimResourceType> resourceTypes(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader) {
        authenticator.authenticate(authorization, tenantHeader);
        return ScimMetadata.resourceTypes();
    }

    @GetMapping("/Schemas")
    public ScimListResponse<ScimSchema> schemas(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader) {
        authenticator.authenticate(authorization, tenantHeader);
        return ScimMetadata.schemas();
    }
}