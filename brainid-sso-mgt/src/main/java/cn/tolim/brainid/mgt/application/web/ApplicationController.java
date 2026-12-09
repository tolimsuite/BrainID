package cn.tolim.brainid.mgt.application.web;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.application.service.ApplicationAdminService;
import cn.tolim.brainid.mgt.application.service.ApplicationAdminService.ApplicationListQuery;
import cn.tolim.brainid.mgt.common.web.LongIdsRequest;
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
@RequestMapping("/applications")
public final class ApplicationController {

    private final ApplicationAdminService applications;
    private final SecurityAccess access;

    public ApplicationController(ApplicationAdminService applications, SecurityAccess access) {
        this.applications = applications;
        this.access = access;
    }

    @GetMapping
    public PageResult<ApplicationNode> list(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "clientId", required = false) String clientId,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "visibility", required = false) String visibility,
            @RequestParam(name = "push", required = false) String push,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size) {
        access.requireLoginId();
        return applications.list(
                new ApplicationListQuery(id, clientId, name, status, visibility, push, sort, page, size));
    }

    @GetMapping("/{id}")
    public ApplicationDetail detail(@PathVariable("id") long id) {
        access.requireLoginId();
        return applications.detail(id);
    }

    @PostMapping
    public ResponseEntity<ApplicationNode> create(
            @Valid @RequestBody ApplicationCreateRequest request) {
        access.requireLoginId();
        ApplicationNode created = applications.create(request);
        return ResponseEntity.created(URI.create(ApiVersion.path("mgt/applications/" + created.id())))
                .body(created);
    }

    @PutMapping("/{id}")
    public ApplicationNode update(
            @PathVariable("id") long id,
            @Valid @RequestBody ApplicationUpdateRequest request) {
        access.requireLoginId();
        return applications.update(id, request);
    }

    @PutMapping("/{id}/status")
    public ApplicationNode updateStatus(
            @PathVariable("id") long id,
            @Valid @RequestBody ApplicationStatusRequest request) {
        access.requireLoginId();
        return applications.updateStatus(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        access.requireLoginId();
        applications.delete(List.of(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public ApplicationDeleteResult batchDelete(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return applications.delete(request.ids());
    }

    @PostMapping("/clear-cache")
    public ApplicationCacheClearResult clearCache() {
        access.requireLoginId();
        return applications.clearCache();
    }

    @GetMapping("/export")
    public void export(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "clientId", required = false) String clientId,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "visibility", required = false) String visibility,
            @RequestParam(name = "push", required = false) String push,
            @RequestParam(name = "sort", required = false) String sort,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String filename = "applications-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        applications.writeCsv(
                new ApplicationListQuery(id, clientId, name, status, visibility, push, sort, null, null),
                response.getWriter());
    }
}