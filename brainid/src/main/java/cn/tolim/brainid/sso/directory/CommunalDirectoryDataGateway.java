package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import com.unboundid.ldap.sdk.ResultCode;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class CommunalDirectoryDataGateway implements DirectoryDataGateway {

    private static final String USERNAME_INST_FILTER = "username = ? and instid = ?";
    private static final String GROUP_CODE_INST_FILTER = "groupcode = ? and instid = ?";
    private static final String GROUP_NAME_INST_FILTER = "groupname = ? and instid = ?";
    private static final String ORG_CODE_INST_FILTER = "orgcode = ? and instid = ?";
    private static final String ORG_NAME_INST_FILTER = "orgname = ? and instid = ?";
    private static final int[] TEXT_ARGUMENTS = {Types.VARCHAR, Types.VARCHAR};
    private static final String STATIC_GROUP = "static";
    private static final String DYNAMIC_GROUP = "dynamic";

    private final UserInfoService userInfoService;
    private final GroupsService groupsService;
    private final GroupMemberService groupMemberService;
    private final OrganizationsService organizationsService;
    private final PasswordPolicyValidatorService passwordPolicyValidatorService;
    private final PasswordEncoder passwordEncoder;
    private final String instId;

    CommunalDirectoryDataGateway(UserInfoService userInfoService,
                                 GroupsService groupsService,
                                 GroupMemberService groupMemberService,
                                 OrganizationsService organizationsService,
                                 PasswordPolicyValidatorService passwordPolicyValidatorService,
                                 PasswordEncoder passwordEncoder,
                                 String instId) {
        this.userInfoService = userInfoService;
        this.groupsService = groupsService;
        this.groupMemberService = groupMemberService;
        this.organizationsService = organizationsService;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.passwordEncoder = passwordEncoder;
        this.instId = instId;
    }

    @Override
    public Optional<DirectoryUser> findUser(String username) {
        return Optional.ofNullable(findUserInfo(username)).map(CommunalDirectoryDataGateway::toUser);
    }

    @Override
    public void createUser(DirectoryUser user, String clearPassword) {
        if (findUserInfo(user.username()) != null) {
            throw new ConflictException("LDAP_USER_EXISTS",
                    "The user " + user.username() + " already exists");
        }
        assertPasswordPolicy(user.username(), clearPassword);
        UserInfo entity = new UserInfo();
        entity.setUsername(user.username());
        entity.setStatus(ConstsStatus.ACTIVE);
        entity.setInstId(instId);
        entity.setPassword(clearPassword);
        applyProfile(entity, user);
        try {
            if (!userInfoService.insert(entity, true)) {
                throw new IllegalStateException(
                        "The user " + user.username() + " could not be inserted");
            }
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("LDAP_USER_EXISTS",
                    "The user " + user.username() + " already exists", exception);
        }
    }

    @Override
    public void updateUser(DirectoryUser user) {
        UserInfo entity = requireUserInfo(user.username());
        applyProfile(entity, user);
        if (!userInfoService.update(entity)) {
            throw new IllegalStateException(
                    "The user " + user.username() + " could not be updated");
        }
    }

    @Override
    public void changePassword(String username, String oldPassword, String newPassword) {
        UserInfo entity = requireUserInfo(username);
        if (oldPassword != null && !passwordEncoder.matches(oldPassword, entity.getPassword())) {
            throw new DirectoryDataRejected(ResultCode.INVALID_CREDENTIALS,
                    "The current password of " + username + " does not match");
        }
        ChangePassword changePassword = new ChangePassword(entity);
        changePassword.setPassword(newPassword);
        changePassword.setConfirmPassword(newPassword);
        if (!userInfoService.changePassword(changePassword, true)) {
            Object policyResult = WebContext.getAttribute(
                    PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT);
            String message = policyResult == null || policyResult.toString().isBlank()
                    ? "The new password does not meet the password policy"
                    : policyResult.toString();
            throw new ValidationException("LDAP_PASSWORD_POLICY_VIOLATION", message);
        }
    }

    @Override
    public void renameUser(String currentUsername, String newUsername) {
        UserInfo entity = requireUserInfo(currentUsername);
        if (findUserInfo(newUsername) != null) {
            throw new ConflictException("LDAP_USER_EXISTS",
                    "The user " + newUsername + " already exists");
        }
        entity.setUsername(newUsername);
        if (!userInfoService.update(entity)) {
            throw new IllegalStateException(
                    "The user " + currentUsername + " could not be renamed");
        }
    }

    @Override
    public void setUserStatus(String username, int status) {
        UserInfo entity = requireUserInfo(username);
        entity.setStatus(status);
        if (!userInfoService.updateStatus(entity)) {
            throw new IllegalStateException(
                    "The status of user " + username + " could not be updated");
        }
    }

    @Override
    public void deleteUser(String username) {
        UserInfo entity = requireUserInfo(username);
        if (!userInfoService.delete(entity)) {
            throw new IllegalStateException("The user " + username + " could not be deleted");
        }
    }

    @Override
    public Optional<DirectoryGroup> findGroup(String code) {
        return Optional.ofNullable(findGroupEntity(code)).map(this::toGroup);
    }

    @Override
    public void createGroup(DirectoryGroup group) {
        if (findGroupEntity(group.groupCode()) != null) {
            throw new ConflictException("LDAP_GROUP_EXISTS",
                    "The group " + group.groupCode() + " already exists");
        }
        Groups entity = new Groups();
        entity.setGroupCode(group.groupCode());
        entity.setGroupName(StringUtils.defaultIfBlank(group.groupName(), group.groupCode()));
        entity.setDescription(group.description());
        entity.setCategory(STATIC_GROUP);
        entity.setStatus(ConstsStatus.ACTIVE);
        entity.setInstId(instId);
        if (!groupsService.insert(entity)) {
            throw new IllegalStateException(
                    "The group " + group.groupCode() + " could not be inserted");
        }
        replaceMembers(entity, group.memberUsernames());
    }

    @Override
    public void updateGroupDescription(String code, String description) {
        Groups entity = requireGroup(code);
        entity.setDescription(description);
        if (!groupsService.update(entity)) {
            throw new IllegalStateException("The group " + code + " could not be updated");
        }
    }

    @Override
    public void renameGroup(String code, String newCode) {
        Groups entity = requireGroup(code);
        if (code.equals(newCode)) {
            return;
        }
        if (findGroupEntity(newCode) != null) {
            throw new ConflictException("LDAP_GROUP_EXISTS",
                    "The group " + newCode + " already exists");
        }
        if (StringUtils.equals(entity.getGroupName(), entity.getGroupCode())) {
            entity.setGroupName(newCode);
        }
        entity.setGroupCode(newCode);
        if (!groupsService.update(entity)) {
            throw new IllegalStateException("The group " + code + " could not be renamed");
        }
    }

    @Override
    public void replaceGroupMembers(String code, List<String> memberUsernames) {
        Groups entity = requireGroup(code);
        if (DYNAMIC_GROUP.equalsIgnoreCase(entity.getCategory())) {
            throw new DirectoryDataRejected(ResultCode.UNWILLING_TO_PERFORM,
                    "The membership of dynamic group " + code + " is computed, not assigned");
        }
        replaceMembers(entity, memberUsernames);
    }

    @Override
    public void deleteGroup(String code) {
        Groups entity = requireGroup(code);
        if (!groupsService.deleteById(entity.getId(), instId)) {
            throw new IllegalStateException("The group " + code + " could not be deleted");
        }
    }

    @Override
    public Optional<DirectoryOrganization> findOrganization(String code) {
        return Optional.ofNullable(findOrganizationEntity(code))
                .map(CommunalDirectoryDataGateway::toOrganization);
    }

    @Override
    public void createOrganization(DirectoryOrganization organization) {
        if (findOrganizationEntity(organization.orgCode()) != null) {
            throw new ConflictException("LDAP_ORGANIZATION_EXISTS",
                    "The organization " + organization.orgCode() + " already exists");
        }
        Organizations entity = new Organizations();
        entity.setOrgCode(organization.orgCode());
        entity.setOrgName(StringUtils.defaultIfBlank(
                organization.orgName(), organization.orgCode()));
        entity.setDescription(organization.description());
        entity.setStatus(ConstsStatus.ACTIVE);
        entity.setInstId(instId);
        if (StringUtils.isNotBlank(organization.parentCode())) {
            Organizations parent = requireOrganization(organization.parentCode());
            entity.setParentId(parent.getId());
            entity.setParentCode(parent.getOrgCode());
        }
        if (!organizationsService.insert(entity)) {
            throw new IllegalStateException(
                    "The organization " + organization.orgCode() + " could not be inserted");
        }
        organizationsService.reorgNamePath(instId);
    }

    @Override
    public void updateOrganizationDescription(String code, String description) {
        Organizations entity = requireOrganization(code);
        entity.setDescription(description);
        if (!organizationsService.update(entity)) {
            throw new IllegalStateException("The organization " + code + " could not be updated");
        }
    }

    @Override
    public void moveOrganization(String code, String parentCode) {
        Organizations entity = requireOrganization(code);
        Organizations parent = StringUtils.isBlank(parentCode)
                ? null : requireOrganization(parentCode);
        if (parent != null) {
            assertNoCycle(entity, parent);
            entity.setParentId(parent.getId());
            entity.setParentCode(parent.getOrgCode());
        } else {
            // The generic update skips null columns, so empty text detaches the root organization.
            entity.setParentId("");
            entity.setParentCode("");
        }
        if (!organizationsService.update(entity)) {
            throw new IllegalStateException("The organization " + code + " could not be moved");
        }
        organizationsService.reorgNamePath(instId);
    }

    @Override
    public void renameOrganization(String code, String newCode) {
        Organizations entity = requireOrganization(code);
        if (code.equals(newCode)) {
            return;
        }
        if (findOrganizationEntity(newCode) != null) {
            throw new ConflictException("LDAP_ORGANIZATION_EXISTS",
                    "The organization " + newCode + " already exists");
        }
        if (StringUtils.equals(entity.getOrgName(), entity.getOrgCode())) {
            entity.setOrgName(newCode);
        }
        entity.setOrgCode(newCode);
        if (!organizationsService.update(entity)) {
            throw new IllegalStateException("The organization " + code + " could not be renamed");
        }
        organizationsService.reorgNamePath(instId);
    }

    @Override
    public void deleteOrganization(String code) {
        Organizations entity = requireOrganization(code);
        boolean hasChildren = organizations().stream()
                .anyMatch(candidate -> entity.getId().equals(candidate.getParentId()));
        if (hasChildren) {
            throw new DirectoryDataRejected(ResultCode.NOT_ALLOWED_ON_NONLEAF,
                    "The organization " + code + " still has child organizations");
        }
        if (!organizationsService.delete(entity)) {
            throw new IllegalStateException("The organization " + code + " could not be deleted");
        }
    }

    private void assertNoCycle(Organizations moving, Organizations parent) {
        Map<String, Organizations> byId = new HashMap<>();
        for (Organizations organization : organizations()) {
            byId.put(organization.getId(), organization);
        }
        Organizations current = parent;
        // Each step walks to one ancestor, so the map bounds the walk and rejects broken chains.
        for (int step = 0; step <= byId.size(); step++) {
            if (current == null) {
                return;
            }
            if (moving.getId().equals(current.getId())) {
                throw new DirectoryDataRejected(ResultCode.CONSTRAINT_VIOLATION,
                        "The organization " + moving.getOrgCode()
                                + " cannot be moved below itself or its descendants");
            }
            current = byId.get(current.getParentId());
        }
        throw new DirectoryDataRejected(ResultCode.CONSTRAINT_VIOLATION,
                "The organization hierarchy of " + moving.getOrgCode() + " is cyclic");
    }

    private void replaceMembers(Groups group, List<String> memberUsernames) {
        List<String> usernames = new ArrayList<>();
        for (String username : memberUsernames) {
            if (StringUtils.isNotBlank(username)) {
                usernames.add(username.trim());
            }
        }
        List<GroupMember> members = new ArrayList<>(usernames.size());
        for (String username : usernames) {
            UserInfo member = findUserInfo(username);
            if (member == null) {
                throw new NotFoundException("LDAP_USER_NOT_FOUND",
                        "The group member " + username + " does not exist");
            }
            members.add(new GroupMember(group.getId(), group.getGroupName(), member.getId(),
                    username, "USER", instId));
        }
        groupMemberService.deleteByGroupId(group.getId(), instId);
        for (GroupMember member : members) {
            if (!groupMemberService.insert(member)) {
                throw new IllegalStateException(
                        "The member " + member.getMemberName() + " of group "
                                + group.getGroupCode() + " could not be inserted");
            }
        }
    }

    private void assertPasswordPolicy(String username, String password) {
        ChangePassword changePassword = new ChangePassword(username, password);
        changePassword.setConfirmPassword(password);
        changePassword.setInstId(instId);
        if (!passwordPolicyValidatorService.validator(changePassword)) {
            Object policyResult = WebContext.getAttribute(
                    PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT);
            String message = policyResult == null || policyResult.toString().isBlank()
                    ? "The password does not meet the password policy"
                    : policyResult.toString();
            throw new ValidationException("LDAP_PASSWORD_POLICY_VIOLATION", message);
        }
    }

    private static void applyProfile(UserInfo entity, DirectoryUser user) {
        entity.setDisplayName(text(user.displayName()));
        entity.setFamilyName(text(user.familyName()));
        entity.setGivenName(text(user.givenName()));
        entity.setEmail(text(user.email()));
        entity.setMobile(text(user.mobile()));
        entity.setWorkPhoneNumber(text(user.telephoneNumber()));
        entity.setEmployeeNumber(text(user.employeeNumber()));
        entity.setJobTitle(text(user.title()));
        entity.setDepartment(text(user.department()));
        entity.setOrganization(text(user.organization()));
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private UserInfo findUserInfo(String username) {
        return userInfoService.findOne(USERNAME_INST_FILTER,
                new Object[]{username, instId}, TEXT_ARGUMENTS);
    }

    private UserInfo requireUserInfo(String username) {
        UserInfo entity = findUserInfo(username);
        if (entity == null) {
            throw new NotFoundException("LDAP_USER_NOT_FOUND",
                    "The user " + username + " does not exist");
        }
        return entity;
    }

    private Groups findGroupEntity(String code) {
        Groups probe = new Groups();
        probe.setInstId(instId);
        probe.setGroupCode(code);
        List<Groups> byCode = groupsService.query(probe);
        if (!byCode.isEmpty()) {
            return byCode.get(0);
        }
        Groups byName = new Groups();
        byName.setInstId(instId);
        byName.setGroupName(code);
        List<Groups> named = groupsService.query(byName);
        return named.isEmpty() ? null : named.get(0);
    }

    private Groups requireGroup(String code) {
        Groups entity = findGroupEntity(code);
        if (entity == null) {
            throw new NotFoundException("LDAP_GROUP_NOT_FOUND",
                    "The group " + code + " does not exist");
        }
        return entity;
    }

    private DirectoryGroup toGroup(Groups entity) {
        List<String> usernames = groupMemberService
                .queryMemberByGroupId(entity.getId(), instId).stream()
                .map(UserInfo::getUsername)
                .toList();
        return new DirectoryGroup(entity.getGroupCode(), entity.getGroupName(),
                entity.getDescription(), usernames, entity.getCategory());
    }

    private Organizations findOrganizationEntity(String code) {
        Organizations probe = new Organizations();
        probe.setInstId(instId);
        probe.setOrgCode(code);
        List<Organizations> byCode = organizationsService.query(probe);
        if (!byCode.isEmpty()) {
            return byCode.get(0);
        }
        Organizations byName = new Organizations();
        byName.setInstId(instId);
        byName.setOrgName(code);
        List<Organizations> named = organizationsService.query(byName);
        return named.isEmpty() ? null : named.get(0);
    }

    private Organizations requireOrganization(String code) {
        Organizations entity = findOrganizationEntity(code);
        if (entity == null) {
            throw new NotFoundException("LDAP_ORGANIZATION_NOT_FOUND",
                    "The organization " + code + " does not exist");
        }
        return entity;
    }

    private List<Organizations> organizations() {
        Organizations probe = new Organizations();
        probe.setInstId(instId);
        return organizationsService.query(probe);
    }

    private static DirectoryUser toUser(UserInfo entity) {
        return new DirectoryUser(entity.getUsername(), entity.getDisplayName(),
                entity.getFamilyName(), entity.getGivenName(), entity.getEmail(),
                entity.getMobile(), entity.getWorkPhoneNumber(), entity.getEmployeeNumber(),
                entity.getJobTitle(), entity.getDepartment(), entity.getOrganization(),
                entity.getPassword(), entity.getStatus());
    }

    private static DirectoryOrganization toOrganization(Organizations entity) {
        return new DirectoryOrganization(entity.getOrgCode(), entity.getOrgName(),
                entity.getDescription(), entity.getParentCode());
    }
}