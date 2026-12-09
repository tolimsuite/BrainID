package cn.tolim.brainid.mgt.usergroup.web;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.common.web.LongIdsRequest;
import cn.tolim.brainid.mgt.usergroup.service.UserGroupFilter;
import cn.tolim.brainid.mgt.usergroup.service.UserGroupService;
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
@RequestMapping("/user-groups")
public final class UserGroupController {

    private final UserGroupService groups;
    private final SecurityAccess access;

    public UserGroupController(UserGroupService groups, SecurityAccess access) {
        this.groups = groups;
        this.access = access;
    }

    @GetMapping
    public UserGroupListResponse list(
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "status", required = false) String status) {
        access.requireLoginId();
        return groups.list(new UserGroupFilter(name, code, status));
    }

    @GetMapping("/{id}")
    public UserGroupDetail detail(@PathVariable("id") long id) {
        access.requireLoginId();
        return groups.detail(id);
    }

    @PostMapping
    public ResponseEntity<UserGroupNode> create(@Valid @RequestBody UserGroupCreateRequest request) {
        access.requireLoginId();
        UserGroupNode created = groups.create(request);
        return ResponseEntity.created(URI.create(ApiVersion.path("mgt/user-groups/" + created.id())))
                .body(created);
    }

    @PutMapping("/{id}")
    public UserGroupNode update(
            @PathVariable("id") long id,
            @Valid @RequestBody UserGroupUpdateRequest request) {
        access.requireLoginId();
        return groups.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        access.requireLoginId();
        groups.delete(List.of(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public UserGroupDeleteResult batchDelete(@Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return groups.delete(request.ids());
    }

    @PutMapping("/order")
    public ResponseEntity<Void> reorder(@Valid @RequestBody UserGroupReorderRequest request) {
        access.requireLoginId();
        groups.reorder(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-sessions")
    public UserGroupSessionsLogoutResult logoutSessions(
            @Valid @RequestBody LongIdsRequest request) {
        access.requireLoginId();
        return groups.logoutSessions(request.ids());
    }

    @GetMapping("/export")
    public void export(
            @RequestParam(name = "name", required = false) String name,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "status", required = false) String status,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String filename = "user-groups-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString());
        groups.writeCsv(new UserGroupFilter(name, code, status), response.getWriter());
    }
}