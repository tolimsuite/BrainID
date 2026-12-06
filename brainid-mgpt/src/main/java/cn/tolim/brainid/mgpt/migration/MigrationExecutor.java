package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.mgpt.group.GroupTree;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class MigrationExecutor {

    private static final int MAX_MESSAGES = 50;
    private static final int MAX_USERNAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 45;
    private static final int MAX_DISPLAY_NAME_LENGTH = 45;
    private static final int MAX_ORG_CODE_LENGTH = 45;
    private static final int MAX_ORG_NAME_LENGTH = 200;
    private static final int MAX_GROUP_CODE_LENGTH = 45;
    private static final int MAX_GROUP_NAME_LENGTH = 100;

    private final UserInfoService userInfoService;
    private final OrganizationsService organizationsService;
    private final GroupsService groupsService;
    private final Clock clock;

    public MigrationExecutor(UserInfoService userInfoService,
                             OrganizationsService organizationsService,
                             GroupsService groupsService,
                             Clock clock) {
        this.userInfoService = userInfoService;
        this.organizationsService = organizationsService;
        this.groupsService = groupsService;
        this.clock = clock;
    }

    public MigrationRunSummary execute(String instId, String operator, MigrationMapping mapping,
                                       List<MigrationRow> rows, boolean dryRun) {
        Map<String, String> organizationIds = new HashMap<>();
        Map<String, String> groupIds = new HashMap<>();
        int succeeded = 0;
        int skipped = 0;
        int failed = 0;
        List<String> messages = new ArrayList<>();
        for (MigrationRow row : rows) {
            String failure = validateRow(row, mapping);
            if (failure != null) {
                failed++;
                addMessage(messages, failure);
                continue;
            }
            String username = text(row, mapping.users().get("username"));
            if (userInfoService.findByUsernameAndInstId(username, instId) != null) {
                skipped++;
                addMessage(messages, "Row " + row.number() + ": user already exists");
                continue;
            }
            if (dryRun) {
                succeeded++;
                continue;
            }
            failure = importRow(row, mapping, instId, operator, organizationIds, groupIds);
            if (failure != null) {
                failed++;
                addMessage(messages, failure);
                continue;
            }
            succeeded++;
        }
        return new MigrationRunSummary(rows.size(), succeeded, skipped, failed, dryRun,
                List.copyOf(messages));
    }

    private String validateRow(MigrationRow row, MigrationMapping mapping) {
        int number = row.number();
        String username = text(row, mapping.users().get("username"));
        if (username == null) {
            return rowMessage(number, "username is required");
        }
        if (username.length() > MAX_USERNAME_LENGTH) {
            return rowMessage(number, "username exceeds " + MAX_USERNAME_LENGTH + " characters");
        }
        String email = text(row, mapping.users().get("email"));
        if (email != null && email.length() > MAX_EMAIL_LENGTH) {
            return rowMessage(number, "email exceeds " + MAX_EMAIL_LENGTH + " characters");
        }
        String displayName = text(row, mapping.users().get("displayName"));
        if (displayName != null && displayName.length() > MAX_DISPLAY_NAME_LENGTH) {
            return rowMessage(number,
                    "displayName exceeds " + MAX_DISPLAY_NAME_LENGTH + " characters");
        }
        String status = text(row, mapping.users().get("status"));
        if (status != null) {
            if (!StringUtils.isNumeric(status) || status.length() > 2) {
                return rowMessage(number, "status must be a number between 1 and 15");
            }
            int statusValue = Integer.parseInt(status);
            if (statusValue < 1 || statusValue > 15) {
                return rowMessage(number, "status must be a number between 1 and 15");
            }
        }
        String userOrgCode = text(row, mapping.users().get("orgCode"));
        if (userOrgCode != null && userOrgCode.length() > MAX_ORG_CODE_LENGTH) {
            return rowMessage(number,
                    "orgCode exceeds " + MAX_ORG_CODE_LENGTH + " characters");
        }
        String orgCode = text(row, mapping.organizations().get("orgCode"));
        if (orgCode != null && orgCode.length() > MAX_ORG_CODE_LENGTH) {
            return rowMessage(number,
                    "organization code exceeds " + MAX_ORG_CODE_LENGTH + " characters");
        }
        String orgName = text(row, mapping.organizations().get("orgName"));
        if (orgName != null && orgName.length() > MAX_ORG_NAME_LENGTH) {
            return rowMessage(number,
                    "organization name exceeds " + MAX_ORG_NAME_LENGTH + " characters");
        }
        String parentCode = text(row, mapping.organizations().get("parentCode"));
        if (parentCode != null && parentCode.length() > MAX_ORG_CODE_LENGTH) {
            return rowMessage(number,
                    "parent organization code exceeds " + MAX_ORG_CODE_LENGTH + " characters");
        }
        String groupCode = text(row, mapping.groups().get("groupCode"));
        if (groupCode != null && groupCode.length() > MAX_GROUP_CODE_LENGTH) {
            return rowMessage(number, "group code exceeds " + MAX_GROUP_CODE_LENGTH + " characters");
        }
        String groupName = text(row, mapping.groups().get("groupName"));
        if (groupName != null && groupName.length() > MAX_GROUP_NAME_LENGTH) {
            return rowMessage(number,
                    "group name exceeds " + MAX_GROUP_NAME_LENGTH + " characters");
        }
        return null;
    }

    private String importRow(MigrationRow row, MigrationMapping mapping, String instId,
                             String operator, Map<String, String> organizationIds,
                             Map<String, String> groupIds) {
        String orgId;
        if (!mapping.organizations().isEmpty()) {
            orgId = ensureOrganization(row, mapping.organizations(), instId, operator,
                    organizationIds);
            if (orgId == null && mappedValuePresent(row, mapping.organizations().get("orgCode"))) {
                return rowMessage(row.number(), "organization could not be created");
            }
        } else {
            orgId = existingOrganizationId(row, mapping.users().get("orgCode"), instId);
        }
        if (mappedValuePresent(row, mapping.groups().get("groupCode"))
                && ensureGroup(row, mapping.groups(), instId, operator, groupIds) == null) {
            return rowMessage(row.number(), "group could not be created");
        }
        String username = text(row, mapping.users().get("username"));
        UserInfo user = new UserInfo();
        user.setId(WebContext.genId());
        user.setInstId(instId);
        user.setUsername(username);
        // Source passwords are never read; the imported account receives a generated credential.
        user.setPassword(userInfoService.randomPassword());
        user.setEmail(text(row, mapping.users().get("email")));
        String displayName = text(row, mapping.users().get("displayName"));
        user.setDisplayName(displayName == null ? username : displayName);
        user.setStatus(status(row, mapping));
        user.setOrgId(orgId);
        user.setUserType("Customer");
        user.setUserState("RESIDENT");
        user.setCreatedBy(operator);
        user.setCreatedDate(Date.from(clock.instant()));
        if (!userInfoService.insert(user, true)) {
            return rowMessage(row.number(), "user could not be created");
        }
        return null;
    }

    private String ensureOrganization(MigrationRow row, Map<String, String> columns,
                                      String instId, String operator,
                                      Map<String, String> organizationIds) {
        String code = text(row, columns.get("orgCode"));
        if (code == null) {
            return null;
        }
        if (organizationIds.containsKey(code)) {
            return organizationIds.get(code);
        }
        Organizations existing = organizationsService.get(Query.builder()
                .eq("instid", instId)
                .eq("orgcode", code));
        if (existing != null) {
            organizationIds.put(code, existing.getId());
            return existing.getId();
        }
        Organizations organization = new Organizations();
        organization.setId(WebContext.genId());
        organization.setInstId(instId);
        organization.setOrgCode(code);
        String name = text(row, columns.get("orgName"));
        organization.setOrgName(name == null ? code : name);
        organization.setType("department");
        organization.setStatus(ConstsStatus.ACTIVE);
        organization.setCreatedBy(operator);
        organization.setCreatedDate(Date.from(clock.instant()));
        applyParent(organization, text(row, columns.get("parentCode")), code, instId);
        if (!organizationsService.insert(organization)) {
            return null;
        }
        organizationIds.put(code, organization.getId());
        return organization.getId();
    }

    private void applyParent(Organizations organization, String parentCode, String code,
                             String instId) {
        organization.setLevel(1);
        if (parentCode == null || parentCode.equals(code)) {
            return;
        }
        Organizations parent = organizationsService.get(Query.builder()
                .eq("instid", instId)
                .eq("orgcode", parentCode));
        if (parent == null) {
            return;
        }
        organization.setParentId(parent.getId());
        organization.setParentCode(parent.getOrgCode());
        organization.setLevel(parent.getLevel() + 1);
    }

    private String existingOrganizationId(MigrationRow row, String column, String instId) {
        String code = text(row, column);
        if (code == null) {
            return null;
        }
        Organizations existing = organizationsService.get(Query.builder()
                .eq("instid", instId)
                .eq("orgcode", code));
        return existing == null ? null : existing.getId();
    }

    private String ensureGroup(MigrationRow row, Map<String, String> columns, String instId,
                               String operator, Map<String, String> groupIds) {
        String code = text(row, columns.get("groupCode"));
        if (code == null) {
            return null;
        }
        if (groupIds.containsKey(code)) {
            return groupIds.get(code);
        }
        Groups existing = groupsService.get(Query.builder()
                .eq("instid", instId)
                .eq("groupcode", code));
        if (existing != null) {
            groupIds.put(code, existing.getId());
            return existing.getId();
        }
        Groups group = new Groups();
        group.setId(WebContext.genId());
        group.setInstId(instId);
        group.setGroupCode(code);
        String name = text(row, columns.get("groupName"));
        group.setGroupName(name == null ? code : name);
        group.setCategory(Groups.Category.STATIC);
        group.setStatus(ConstsStatus.ACTIVE);
        group.setCreatedBy(operator);
        group.setCreatedDate(Date.from(clock.instant()));
        group.setCodePath(GroupTree.rootPath(group.getId()));
        if (!groupsService.insert(group)) {
            return null;
        }
        groupIds.put(code, group.getId());
        return group.getId();
    }

    private static int status(MigrationRow row, MigrationMapping mapping) {
        String value = text(row, mapping.users().get("status"));
        return value == null ? ConstsStatus.ACTIVE : Integer.parseInt(value);
    }

    private static boolean mappedValuePresent(MigrationRow row, String column) {
        return text(row, column) != null;
    }

    private static String text(MigrationRow row, String column) {
        if (column == null) {
            return null;
        }
        String value = row.values().get(column);
        return StringUtils.isBlank(value) ? null : value.trim();
    }

    private static String rowMessage(int number, String detail) {
        return "Row " + number + ": " + detail;
    }

    private static void addMessage(List<String> messages, String message) {
        if (messages.size() < MAX_MESSAGES) {
            messages.add(message);
        }
    }
}