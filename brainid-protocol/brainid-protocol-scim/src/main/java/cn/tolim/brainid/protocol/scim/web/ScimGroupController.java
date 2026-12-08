package cn.tolim.brainid.protocol.scim.web;

import java.net.URI;
import java.util.List;

import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.filter.ScimFilterParser;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.service.ScimGroupService;
import cn.tolim.brainid.core.tenant.context.TenantHeaderResolver;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/Groups")
public final class ScimGroupController {

    private static final String AUTHORIZATION = HttpHeaders.AUTHORIZATION;
    private static final String TENANT = TenantHeaderResolver.HEADER_NAME;
    private static final String IF_MATCH = HttpHeaders.IF_MATCH;

    private final ScimAuthenticator authenticator;
    private final ScimGroupService groups;
    private final ScimPatchParser patchParser;

    public ScimGroupController(
            ScimAuthenticator authenticator, ScimGroupService groups, ScimPatchParser patchParser) {
        this.authenticator = authenticator;
        this.groups = groups;
        this.patchParser = patchParser;
    }

    @GetMapping
    public ScimListResponse<ScimGroupResponse> list(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestParam(name = "filter", required = false) String filter,
            @RequestParam(name = "startIndex", defaultValue = "1") int startIndex,
            @RequestParam(name = "count", defaultValue = "100") int count) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimPage page = new ScimPage(startIndex, count);
        ScimPageResult<ScimGroup> result = groups.list(caller, ScimFilterParser.parseGroup(filter), page);
        return ScimGroupMapping.listResponse(result, page);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ScimGroupResponse> get(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @PathVariable("id") long id) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimGroup group = groups.get(caller, id);
        return ResponseEntity.ok()
                .eTag(ScimETags.version(group.version()))
                .body(ScimGroupMapping.response(group));
    }

    @PostMapping
    public ResponseEntity<ScimGroupResponse> create(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @Valid @RequestBody ScimGroupCreateRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimGroup group = groups.create(caller, ScimGroupMapping.draft(request));
        URI location = URI.create(ScimGroupMapping.location(group.orgUnitId()));
        return ResponseEntity.created(location)
                .eTag(ScimETags.version(group.version()))
                .body(ScimGroupMapping.response(group));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ScimGroupResponse> replace(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id,
            @Valid @RequestBody ScimGroupReplaceRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimGroup group = groups.replace(
                caller, id, ScimGroupMapping.draft(request), ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.ok()
                .eTag(ScimETags.version(group.version()))
                .body(ScimGroupMapping.response(group));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ScimGroupResponse> patch(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id,
            @Valid @RequestBody ScimPatchRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        List<ScimPatchOperation> operations = patchParser.parse(request.operations());
        ScimGroup group = groups.patch(caller, id, operations, ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.ok()
                .eTag(ScimETags.version(group.version()))
                .body(ScimGroupMapping.response(group));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        groups.delete(caller, id, ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.noContent().build();
    }
}