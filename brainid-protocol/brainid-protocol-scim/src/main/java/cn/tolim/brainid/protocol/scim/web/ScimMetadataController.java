package cn.tolim.brainid.protocol.scim.web;

import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class ScimMetadataController {

    private static final String AUTHORIZATION = HttpHeaders.AUTHORIZATION;

    private final ScimAuthenticator authenticator;

    public ScimMetadataController(ScimAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @GetMapping("/ServiceProviderConfig")
    public ScimServiceProviderConfig serviceProviderConfig(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization) {
        authenticator.authenticate(authorization);
        return ScimMetadata.serviceProviderConfig();
    }

    @GetMapping("/ResourceTypes")
    public ScimListResponse<ScimResourceType> resourceTypes(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization) {
        authenticator.authenticate(authorization);
        return ScimMetadata.resourceTypes();
    }

    @GetMapping("/Schemas")
    public ScimListResponse<ScimSchema> schemas(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization) {
        authenticator.authenticate(authorization);
        return ScimMetadata.schemas();
    }
}