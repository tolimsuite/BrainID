package cn.tolim.brainid.mgt.application.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAccessMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAccessMapper.AccessTargetRow;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.application.web.AccessTarget;
import cn.tolim.brainid.mgt.application.web.ApplicationAccessUpdateRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationAccessView;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import org.springframework.transaction.annotation.Transactional;

public class ApplicationAccessService {

    private static final String TARGET_TYPE = "application";
    private static final int MAX_TARGETS = 1000;

    private final ApplicationAdminMapper applications;
    private final ApplicationAccessMapper access;
    private final OrganizationMapper organizations;
    private final LocalAccountProvisioning accounts;
    private final UserGroupMapper groups;
    private final AuditRecorder audit;

    public ApplicationAccessService(
            ApplicationAdminMapper applications,
            ApplicationAccessMapper access,
            OrganizationMapper organizations,
            LocalAccountProvisioning accounts,
            UserGroupMapper groups,
            AuditRecorder audit) {
        this.applications = applications;
        this.access = access;
        this.organizations = organizations;
        this.accounts = accounts;
        this.groups = groups;
        this.audit = audit;
    }

    public ApplicationAccessView get(long applicationId) {
        requireApplication(applicationId);
        return new ApplicationAccessView(
                access.findOrganizations(applicationId).stream().map(ApplicationAccessService::toTarget).toList(),
                access.findUsers(applicationId).stream().map(ApplicationAccessService::toTarget).toList(),
                access.findGroups(applicationId).stream().map(ApplicationAccessService::toTarget).toList());
    }

    @Transactional
    public ApplicationAccessView replace(long applicationId, ApplicationAccessUpdateRequest request) {
        requireApplication(applicationId);
        List<Long> organizationIds = distinct(request.organizationIds());
        List<Long> userIds = distinct(request.userIds());
        List<Long> groupIds = distinct(request.groupIds());
        requireExisting("organization", organizationIds,
                organizations.selectBatchIds(organizationIds).size());
        requireExisting("user", userIds, accounts.findAccounts(userIds).size());
        requireExisting("user group", groupIds, groups.selectBatchIds(groupIds).size());

        access.deleteOrganizations(applicationId);
        access.deleteUsers(applicationId);
        access.deleteGroups(applicationId);
        if (!organizationIds.isEmpty()) {
            access.insertOrganizations(applicationId, organizationIds);
        }
        if (!userIds.isEmpty()) {
            access.insertUsers(applicationId, userIds);
        }
        if (!groupIds.isEmpty()) {
            access.insertGroups(applicationId, groupIds);
        }
        audit.record("APPLICATION_ACCESS_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(applicationId),
                Map.of("organizations", (long) organizationIds.size(),
                        "users", (long) userIds.size(),
                        "groups", (long) groupIds.size()));
        return get(applicationId);
    }

    private void requireApplication(long applicationId) {
        if (applications.selectById(applicationId) == null) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "application not found: " + applicationId);
        }
    }

    private static List<Long> distinct(List<Long> ids) {
        if (ids == null) {
            return List.of();
        }
        List<Long> distinct = ids.stream().distinct().toList();
        if (distinct.size() > MAX_TARGETS) {
            throw invalid("at most " + MAX_TARGETS + " entries are allowed per access target type");
        }
        return distinct;
    }

    private static void requireExisting(String type, List<Long> ids, int found) {
        if (found != ids.size()) {
            throw invalid("some " + type + " identifiers do not exist: "
                    + ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
    }

    private static AccessTarget toTarget(AccessTargetRow row) {
        return new AccessTarget(row.id(), row.name(), row.secondary());
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}