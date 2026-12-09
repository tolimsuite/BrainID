package cn.tolim.brainid.mgt.application.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationLinkMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationLinkMapper.LinkTargetRow;
import cn.tolim.brainid.mgt.application.web.ApplicationLinkTarget;
import cn.tolim.brainid.mgt.application.web.ApplicationLinksUpdateRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationLinksView;
import org.springframework.transaction.annotation.Transactional;

public class ApplicationLinkService {

    private static final String TARGET_TYPE = "application";
    private static final int MAX_LINKS = 100;

    private final ApplicationAdminMapper applications;
    private final ApplicationLinkMapper links;
    private final AuditRecorder audit;

    public ApplicationLinkService(
            ApplicationAdminMapper applications,
            ApplicationLinkMapper links,
            AuditRecorder audit) {
        this.applications = applications;
        this.links = links;
        this.audit = audit;
    }

    public ApplicationLinksView get(long applicationId) {
        requireApplication(applicationId);
        return new ApplicationLinksView(
                links.findLinks(applicationId).stream()
                        .map(ApplicationLinkService::toTarget)
                        .toList());
    }

    @Transactional
    public ApplicationLinksView replace(long applicationId, ApplicationLinksUpdateRequest request) {
        requireApplication(applicationId);
        List<Long> targets = request.applicationIds() == null
                ? List.of()
                : request.applicationIds().stream().distinct().toList();
        if (targets.size() > MAX_LINKS) {
            throw invalid("at most " + MAX_LINKS + " linked applications are allowed");
        }
        if (targets.contains(applicationId)) {
            throw invalid("an application cannot be linked to itself");
        }
        if (!targets.isEmpty() && applications.selectBatchIds(targets).size() != targets.size()) {
            throw invalid("some linked application identifiers do not exist: "
                    + targets.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        links.deleteLinks(applicationId);
        for (Long target : targets) {
            long low = Math.min(applicationId, target);
            long high = Math.max(applicationId, target);
            links.insertLink(low, high);
        }
        audit.record("APPLICATION_LINKS_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(applicationId), Map.of("links", (long) targets.size()));
        return get(applicationId);
    }

    private void requireApplication(long applicationId) {
        if (applications.selectById(applicationId) == null) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "application not found: " + applicationId);
        }
    }

    private static ApplicationLinkTarget toTarget(LinkTargetRow row) {
        return new ApplicationLinkTarget(row.id(), row.name(), row.clientId());
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}