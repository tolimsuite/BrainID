package cn.tolim.brainid.mgt.organization.web;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.common.web.LongIdsRequest;
import cn.tolim.brainid.mgt.organization.service.OrganizationFilter;
import cn.tolim.brainid.mgt.organization.service.OrganizationService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/organizations")
public final class OrganizationController {

    private final OrganizationService organizations;
    private final SecurityAccess access;

    public OrganizationController(OrganizationService organizations, SecurityAccess access) {
        this.organizations = organizations;
        this.access = access;
    }

    @GetMapping
    public OrganizationTreeResponse list(
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "status", required = false) String status) {
        access.requireLoginId();
        return organizations.list(new OrganizationFilter(name, code, status));
    }

    @PostMapping
    public ResponseEntity<OrganizationNode> create(@Valid @RequestBody OrganizationCreateRequest request) {
        access.requireLoginId();
        OrganizationNode created = organizations.create(request);
        return ResponseEntity.created(
                        URI.create(ApiVersion.path("mgt/organizations/" + created.id())))
                .body(created);
    }

    @PutMapping("/{id}")
    public OrganizationNode update(
            @PathVariable("id") long id,
            @Valid @RequestBody OrganizationUpdateRequest request) {
        access.requireLoginId();
        return organizations.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        access.requireLoginId();
        organizations.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public OrganizationDeleteResult batchDelete(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return organizations.batchDelete(request.ids());
    }

    @PutMapping("/order")
    public ResponseEntity<Void> reorder(@Valid @RequestBody OrganizationReorderRequest request) {
        access.requireLoginId();
        organizations.reorder(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-sessions")
    public OrganizationSessionsLogoutResult logoutSessions(
            @Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return organizations.logoutSessions(request.ids());
    }

    @GetMapping("/export")
    public void export(
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "status", required = false) String status,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String filename = "organizations-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        organizations.writeCsv(new OrganizationFilter(name, code, status), response.getWriter());
    }
}