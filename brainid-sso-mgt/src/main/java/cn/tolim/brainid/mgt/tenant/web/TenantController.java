package cn.tolim.brainid.mgt.tenant.web;

import java.util.List;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.tenant.service.TenantAdminService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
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
@RequestMapping("/tenants")
public final class TenantController {

    private final TenantAdminService tenants;
    private final SecurityAccess access;

    public TenantController(TenantAdminService tenants, SecurityAccess access) {
        this.tenants = tenants;
        this.access = access;
    }

    @GetMapping
    public TenantPageResponse list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        return tenants.list(keyword, status, page, size);
    }

    @PostMapping
    public ResponseEntity<TenantProfileResponse> create(@Valid @RequestBody TenantCreateRequest request) {
        access.requireLoginId();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(tenants.create(request.code(), request.name()));
    }

    @GetMapping("/{id}")
    public TenantProfileResponse get(@PathVariable("id") long id) {
        access.requireLoginId();
        return tenants.get(id);
    }

    @PutMapping("/{id}")
    public TenantProfileResponse update(
            @PathVariable("id") long id,
            @Valid @RequestBody TenantUpdateRequest request) {
        access.requireLoginId();
        return tenants.update(id, request.name(), request.status());
    }

    @PutMapping("/{id}/profile")
    public TenantProfileResponse updateProfile(
            @PathVariable("id") long id,
            @RequestBody TenantProfileUpdateRequest request) {
        access.requireLoginId();
        return tenants.updateProfile(id, request.branding(), request.settings(), request.quota());
    }

    @GetMapping("/{id}/members")
    public List<TenantMemberView> members(@PathVariable("id") long id) {
        access.requireLoginId();
        return tenants.members(id);
    }

    @PostMapping("/{id}/members")
    public TenantMemberView addMember(
            @PathVariable("id") long id,
            @Valid @RequestBody TenantMemberAddRequest request) {
        access.requireLoginId();
        return tenants.addMember(id, request.loginName());
    }

    @DeleteMapping("/{id}/members/{accountId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable("id") long id,
            @PathVariable("accountId") long accountId) {
        access.requireLoginId();
        tenants.removeMember(id, accountId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}