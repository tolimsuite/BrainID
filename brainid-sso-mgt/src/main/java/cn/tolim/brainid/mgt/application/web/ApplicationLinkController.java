package cn.tolim.brainid.mgt.application.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.application.service.ApplicationLinkService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/applications/{applicationId}/links")
public final class ApplicationLinkController {

    private final ApplicationLinkService links;
    private final SecurityAccess security;

    public ApplicationLinkController(ApplicationLinkService links, SecurityAccess security) {
        this.links = links;
        this.security = security;
    }

    @GetMapping
    public ApplicationLinksView get(@PathVariable("applicationId") long applicationId) {
        security.requireLoginId();
        return links.get(applicationId);
    }

    @PutMapping
    public ApplicationLinksView replace(
            @PathVariable("applicationId") long applicationId,
            @Valid @RequestBody ApplicationLinksUpdateRequest request) {
        security.requireLoginId();
        return links.replace(applicationId, request);
    }
}