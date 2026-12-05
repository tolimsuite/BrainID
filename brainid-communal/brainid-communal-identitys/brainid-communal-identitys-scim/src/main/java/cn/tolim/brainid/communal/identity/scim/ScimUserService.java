package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatchApplier;
import cn.tolim.brainid.communal.identity.scim.resources.ScimEnterprise;
import cn.tolim.brainid.communal.identity.scim.resources.ScimFormattedName;
import cn.tolim.brainid.communal.identity.scim.resources.ScimGroupRef;
import cn.tolim.brainid.communal.identity.scim.resources.ScimManager;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMeta;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUser;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUserEmail;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUserPhoneNumber;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
public class ScimUserService {

    private final UserInfoService userInfoService;
    private final GroupsService groupsService;

    public ScimUserService(UserInfoService userInfoService, GroupsService groupsService) {
        this.userInfoService = userInfoService;
        this.groupsService = groupsService;
    }

    @Transactional(readOnly = true)
    public ScimUser get(String instId, String id) {
        return toScimUser(requireUser(instId, id));
    }

    @Transactional(readOnly = true)
    public ScimSearchResult<ScimUser> search(String instId, ScimParameters parameters) {
        parameters.parse();
        UserInfo queryModel = new UserInfo();
        queryModel.setInstId(instId);
        queryModel.setPageSize(parameters.getCount());
        queryModel.calculate(parameters.getStartIndex());
        JpaPageResults<UserInfo> results = userInfoService.fetchPageResults(queryModel);
        List<ScimUser> rows = new ArrayList<>();
        for (UserInfo user : results.getRows()) {
            rows.add(toScimUser(user));
        }
        return new ScimSearchResult<>(rows, results.getRecords(),
                queryModel.getPageSize(), parameters.getStartIndex());
    }

    @Transactional
    public ScimUser create(String instId, ScimUser scimUser) {
        UserInfo userInfo = toUserInfo(scimUser);
        userInfo.setInstId(instId);
        if (!userInfoService.insert(userInfo)) {
            throw new ValidationException("SCIM_USER_CREATE_FAILED",
                    "User could not be created");
        }
        return get(instId, userInfo.getId());
    }

    @Transactional
    public ScimUser replace(String instId, String id, ScimUser scimUser) {
        UserInfo existing = requireUser(instId, id);
        requireUniqueUsername(instId, id, scimUser.getUserName());
        UserInfo userInfo = toUserInfo(scimUser);
        userInfo.setId(id);
        userInfo.setInstId(instId);
        applyProfile(scimUser, userInfo, existing.getStatus());
        userInfo.setModifiedDate(new Date());
        if (!userInfoService.update(userInfo)) {
            throw new ValidationException("SCIM_USER_UPDATE_FAILED",
                    "User could not be updated: " + id);
        }
        return get(instId, id);
    }

    @Transactional
    public ScimUser patch(String instId, String id, ScimPatch patch) {
        UserInfo existing = requireUser(instId, id);
        ScimUser patched = ScimPatchApplier.apply(toScimUser(existing), patch);
        requireUniqueUsername(instId, id, patched.getUserName());
        UserInfo userInfo = toUserInfo(patched);
        userInfo.setId(id);
        userInfo.setInstId(instId);
        applyProfile(patched, userInfo, existing.getStatus());
        userInfo.setModifiedDate(new Date());
        if (!userInfoService.update(userInfo)) {
            throw new ValidationException("SCIM_USER_UPDATE_FAILED",
                    "User could not be updated: " + id);
        }
        return get(instId, id);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireUser(instId, id);
        if (!userInfoService.delete(id, instId)) {
            throw new ValidationException("SCIM_USER_DELETE_FAILED",
                    "User could not be deleted: " + id);
        }
    }

    private UserInfo requireUser(String instId, String id) {
        UserInfo user = userInfoService.get(id, instId);
        if (user == null) {
            throw new NotFoundException("SCIM_USER_NOT_FOUND", "User was not found: " + id);
        }
        return user;
    }

    private void requireUniqueUsername(String instId, String id, String username) {
        if (username == null) {
            return;
        }
        UserInfo duplicate = userInfoService.findByUsernameAndInstId(username, instId);
        if (duplicate != null && !duplicate.getId().equals(id)) {
            throw new ConflictException("SCIM_USERNAME_CONFLICT",
                    "A user with this userName already exists: " + username);
        }
    }

    private ScimUser toScimUser(UserInfo userInfo) {
        ScimUser scimUser = new ScimUser();
        scimUser.setId(userInfo.getId());
        scimUser.setExternalId(userInfo.getId());
        scimUser.setDisplayName(userInfo.getDisplayName());
        scimUser.setUserName(userInfo.getUsername());
        scimUser.setName(new ScimFormattedName(
                userInfo.getFormattedName(),
                userInfo.getFamilyName(),
                userInfo.getGivenName(),
                userInfo.getMiddleName(),
                userInfo.getHonorificPrefix(),
                userInfo.getHonorificSuffix()));
        scimUser.setNickName(userInfo.getNickName());
        scimUser.setTitle(userInfo.getJobTitle());
        scimUser.setUserType(userInfo.getUserType());

        ScimEnterprise enterprise = new ScimEnterprise();
        enterprise.setDepartmentId(userInfo.getDepartmentId());
        enterprise.setDepartment(userInfo.getDepartment());
        enterprise.setCostCenter(userInfo.getCostCenter());
        enterprise.setManager(new ScimManager(userInfo.getManagerId(), userInfo.getManager()));
        enterprise.setDivision(userInfo.getDivision());
        enterprise.setEmployeeNumber(userInfo.getEmployeeNumber());
        scimUser.setEnterprise(enterprise);

        List<String> organizations = new ArrayList<>();
        organizations.add(userInfo.getDepartmentId());
        scimUser.setOrganization(organizations);

        List<String> groupIds = new ArrayList<>();
        List<ScimGroupRef> groups = new ArrayList<>();
        for (Groups group : groupsService.queryByUserId(userInfo.getId(), userInfo.getInstId())) {
            groupIds.add(group.getId());
            groups.add(new ScimGroupRef(group.getId(), group.getGroupName()));
        }
        scimUser.setGroup(groupIds);
        scimUser.setGroups(groups);

        scimUser.setTimezone(userInfo.getTimeZone());
        scimUser.setLocale(userInfo.getLocale());
        scimUser.setPreferredLanguage(userInfo.getPreferredLanguage());
        scimUser.setActive(userInfo.getStatus() == ConstsStatus.ACTIVE);

        List<ScimUserEmail> emails = new ArrayList<>();
        if (StringUtils.isNotBlank(userInfo.getEmail())) {
            emails.add(new ScimUserEmail(userInfo.getEmail(),
                    ScimUserEmail.UserEmailType.OTHER, true));
        }
        if (StringUtils.isNotBlank(userInfo.getWorkEmail())) {
            emails.add(new ScimUserEmail(userInfo.getWorkEmail(),
                    ScimUserEmail.UserEmailType.WORK, false));
        }
        if (StringUtils.isNotBlank(userInfo.getHomeEmail())) {
            emails.add(new ScimUserEmail(userInfo.getHomeEmail(),
                    ScimUserEmail.UserEmailType.HOME, false));
        }
        if (!emails.isEmpty()) {
            scimUser.setEmails(emails);
        }

        List<ScimUserPhoneNumber> phoneNumbers = new ArrayList<>();
        if (StringUtils.isNotBlank(userInfo.getMobile())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getMobile(),
                    ScimUserPhoneNumber.UserPhoneNumberType.MOBILE, true));
        }
        if (StringUtils.isNotBlank(userInfo.getWorkPhoneNumber())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getWorkPhoneNumber(),
                    ScimUserPhoneNumber.UserPhoneNumberType.WORK, false));
        }
        if (StringUtils.isNotBlank(userInfo.getHomePhoneNumber())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getHomePhoneNumber(),
                    ScimUserPhoneNumber.UserPhoneNumberType.HOME, false));
        }
        if (!phoneNumbers.isEmpty()) {
            scimUser.setPhoneNumbers(phoneNumbers);
        }

        ScimMeta meta = new ScimMeta("User");
        if (userInfo.getCreatedDate() != null) {
            meta.setCreated(userInfo.getCreatedDate());
        }
        if (userInfo.getModifiedDate() != null) {
            meta.setLastModified(userInfo.getModifiedDate());
        }
        scimUser.setMeta(meta);
        return scimUser;
    }

    private static UserInfo toUserInfo(ScimUser scimUser) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(scimUser.getId());
        userInfo.setUsername(scimUser.getUserName());
        return userInfo;
    }

    // A patch starts from the stored representation, so an absent attribute is written as empty to clear it.
    private static void applyProfile(ScimUser scimUser, UserInfo userInfo, int fallbackStatus) {
        userInfo.setDisplayName(text(scimUser.getDisplayName()));
        userInfo.setJobTitle(text(scimUser.getTitle()));
        Boolean active = scimUser.getActive();
        userInfo.setStatus(active == null ? fallbackStatus : active
                ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE);
        applyName(scimUser.getName(), userInfo);
        applyEmails(scimUser.getEmails(), userInfo);
        applyPhoneNumbers(scimUser.getPhoneNumbers(), userInfo);
    }

    private static void applyName(ScimFormattedName name, UserInfo userInfo) {
        userInfo.setGivenName(name == null ? "" : text(name.getGivenName()));
        userInfo.setFamilyName(name == null ? "" : text(name.getFamilyName()));
        userInfo.setMiddleName(name == null ? "" : text(name.getMiddleName()));
        userInfo.setFormattedName(name == null ? "" : text(name.getFormatted()));
        userInfo.setHonorificPrefix(name == null ? "" : text(name.getHonorificPrefix()));
        userInfo.setHonorificSuffix(name == null ? "" : text(name.getHonorificSuffix()));
    }

    private static void applyEmails(List<ScimUserEmail> emails, UserInfo userInfo) {
        String primary = "";
        String work = "";
        String home = "";
        if (emails != null) {
            for (ScimUserEmail email : emails) {
                String value = text(email.getValue());
                if (ScimUserEmail.UserEmailType.WORK.equalsIgnoreCase(email.getType())) {
                    work = value;
                } else if (ScimUserEmail.UserEmailType.HOME.equalsIgnoreCase(email.getType())) {
                    home = value;
                } else {
                    primary = value;
                }
            }
        }
        userInfo.setEmail(primary);
        userInfo.setWorkEmail(work);
        userInfo.setHomeEmail(home);
    }

    private static void applyPhoneNumbers(List<ScimUserPhoneNumber> phoneNumbers,
                                          UserInfo userInfo) {
        String mobile = "";
        String work = "";
        String home = "";
        if (phoneNumbers != null) {
            for (ScimUserPhoneNumber phone : phoneNumbers) {
                String value = text(phone.getValue());
                if (ScimUserPhoneNumber.UserPhoneNumberType.WORK.equalsIgnoreCase(phone.getType())) {
                    work = value;
                } else if (ScimUserPhoneNumber.UserPhoneNumberType.HOME
                        .equalsIgnoreCase(phone.getType())) {
                    home = value;
                } else {
                    mobile = value;
                }
            }
        }
        userInfo.setMobile(mobile);
        userInfo.setWorkPhoneNumber(work);
        userInfo.setHomePhoneNumber(home);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}