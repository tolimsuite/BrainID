package cn.tolim.brainid.mgt.user.web;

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
import cn.tolim.brainid.mgt.common.web.LongIdsRequest;
import cn.tolim.brainid.mgt.user.service.UserAdminService;
import cn.tolim.brainid.mgt.user.service.UserAdminService.UserListQuery;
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
@RequestMapping("/users")
public final class UserController {

    private final UserAdminService users;
    private final SecurityAccess access;

    public UserController(UserAdminService users, SecurityAccess access) {
        this.users = users;
        this.access = access;
    }

    @GetMapping
    public PageResult<UserSummary> list(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "organizationId", required = false) String organizationId,
            @RequestParam(name = "departmentScope", required = false) String departmentScope,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size) {
        access.requireLoginId();
        return users.list(new UserListQuery(
                id, name, phone, email, status, source, organizationId, departmentScope, sort, page, size));
    }

    @GetMapping("/recycle-bin")
    public PageResult<UserSummary> recycleBin(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "organizationId", required = false) String organizationId,
            @RequestParam(name = "departmentScope", required = false) String departmentScope,
            @RequestParam(name = "sort", required = false) String sort,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size) {
        access.requireLoginId();
        return users.recycleList(new UserListQuery(
                id, name, phone, email, status, source, organizationId, departmentScope, sort, page, size));
    }

    @GetMapping("/{id}")
    public UserDetail detail(@PathVariable("id") long id) {
        access.requireLoginId();
        return users.detail(id);
    }

    @PostMapping
    public ResponseEntity<UserSummary> create(@Valid @RequestBody UserCreateRequest request) {
        access.requireLoginId();
        UserSummary created = users.create(request);
        return ResponseEntity.created(URI.create(ApiVersion.path("mgt/users/" + created.id())))
                .body(created);
    }

    @PutMapping("/{id}")
    public UserSummary updateProfile(
            @PathVariable("id") long id,
            @Valid @RequestBody UserProfileUpdateRequest request) {
        access.requireLoginId();
        return users.updateProfile(id, request);
    }

    @PutMapping("/{id}/password")
    public ResponseEntity<Void> resetPassword(
            @PathVariable("id") long id,
            @Valid @RequestBody UserPasswordRequest request) {
        access.requireLoginId();
        users.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        access.requireLoginId();
        users.delete(List.of(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public UserDeleteResult batchDelete(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return users.delete(request.ids());
    }

    @PostMapping("/logout-sessions")
    public UserSessionsLogoutResult logoutSessions(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return users.logoutSessions(request.ids());
    }

    @PostMapping("/logout-all")
    public UserSessionsLogoutResult logoutAll() {
        access.requireLoginId();
        return users.logoutAll();
    }

    @PostMapping("/{id}/restore")
    public UserDeleteResult restore(@PathVariable("id") long id) {
        access.requireLoginId();
        return users.restore(List.of(id));
    }

    @PostMapping("/batch-restore")
    public UserDeleteResult batchRestore(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return users.restore(request.ids());
    }

    @PostMapping("/{id}/purge")
    public UserDeleteResult purge(@PathVariable("id") long id) {
        access.requireLoginId();
        return users.purge(List.of(id));
    }

    @PostMapping("/batch-purge")
    public UserDeleteResult batchPurge(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return users.purge(request.ids());
    }

    @GetMapping("/export")
    public void export(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "organizationId", required = false) String organizationId,
            @RequestParam(name = "departmentScope", required = false) String departmentScope,
            @RequestParam(name = "sort", required = false) String sort,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String filename = "users-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        users.writeCsv(
                new UserListQuery(id, name, phone, email, status, source, organizationId,
                        departmentScope, sort, null, null),
                response.getWriter());
    }

    @GetMapping("/recycle-bin/export")
    public void exportRecycleBin(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "phone", required = false) String phone,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "organizationId", required = false) String organizationId,
            @RequestParam(name = "departmentScope", required = false) String departmentScope,
            @RequestParam(name = "sort", required = false) String sort,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String filename = "recycle-bin-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        users.writeRecycleCsv(
                new UserListQuery(id, name, phone, email, status, source, organizationId,
                        departmentScope, sort, null, null),
                response.getWriter());
    }
}