package cn.tolim.brainid.protocol.scim.web;

import java.net.URI;
import java.util.List;

import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.filter.ScimFilterParser;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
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
@RequestMapping("/Users")
public final class ScimUserController {

    private static final String AUTHORIZATION = HttpHeaders.AUTHORIZATION;
    private static final String TENANT = TenantHeaderResolver.HEADER_NAME;
    private static final String IF_MATCH = HttpHeaders.IF_MATCH;

    private final ScimAuthenticator authenticator;
    private final ScimUserService users;
    private final ScimPatchParser patchParser;

    public ScimUserController(
            ScimAuthenticator authenticator, ScimUserService users, ScimPatchParser patchParser) {
        this.authenticator = authenticator;
        this.users = users;
        this.patchParser = patchParser;
    }

    @GetMapping
    public ScimListResponse<ScimUserResponse> list(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestParam(name = "filter", required = false) String filter,
            @RequestParam(name = "startIndex", defaultValue = "1") int startIndex,
            @RequestParam(name = "count", defaultValue = "100") int count) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimPage page = new ScimPage(startIndex, count);
        ScimPageResult<ScimUser> result = users.list(caller, ScimFilterParser.parseUser(filter), page);
        return ScimUserMapping.listResponse(result, page);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ScimUserResponse> get(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @PathVariable("id") long id) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimUser user = users.get(caller, id);
        return ResponseEntity.ok()
                .eTag(ScimETags.version(user.version()))
                .body(ScimUserMapping.response(user));
    }

    @PostMapping
    public ResponseEntity<ScimUserResponse> create(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @Valid @RequestBody ScimUserCreateRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimUser user = users.create(caller, ScimUserMapping.draft(request));
        URI location = URI.create(ScimUserMapping.location(user.accountId()));
        return ResponseEntity.created(location)
                .eTag(ScimETags.version(user.version()))
                .body(ScimUserMapping.response(user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ScimUserResponse> replace(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id,
            @Valid @RequestBody ScimUserReplaceRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        ScimUser user = users.replace(
                caller, id, ScimUserMapping.draft(request), ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.ok()
                .eTag(ScimETags.version(user.version()))
                .body(ScimUserMapping.response(user));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ScimUserResponse> patch(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id,
            @Valid @RequestBody ScimPatchRequest request) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        List<ScimPatchOperation> operations = patchParser.parse(request.operations());
        ScimUser user = users.patch(caller, id, operations, ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.ok()
                .eTag(ScimETags.version(user.version()))
                .body(ScimUserMapping.response(user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @RequestHeader(name = AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = TENANT, required = false) String tenantHeader,
            @RequestHeader(name = IF_MATCH, required = false) String ifMatch,
            @PathVariable("id") long id) {
        ScimCaller caller = authenticator.authenticate(authorization, tenantHeader);
        users.delete(caller, id, ScimETags.expectedVersion(ifMatch));
        return ResponseEntity.noContent().build();
    }
}