package cn.tolim.brainid.mgt.application.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.application.service.ApplicationAccessService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/applications/{applicationId}/access")
public final class ApplicationAccessController {

    private final ApplicationAccessService access;
    private final SecurityAccess security;

    public ApplicationAccessController(ApplicationAccessService access, SecurityAccess security) {
        this.access = access;
        this.security = security;
    }

    @GetMapping
    public ApplicationAccessView get(@PathVariable("applicationId") long applicationId) {
        security.requireLoginId();
        return access.get(applicationId);
    }

    @PutMapping
    public ApplicationAccessView replace(
            @PathVariable("applicationId") long applicationId,
            @Valid @RequestBody ApplicationAccessUpdateRequest request) {
        security.requireLoginId();
        return access.replace(applicationId, request);
    }
}