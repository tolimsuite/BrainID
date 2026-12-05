package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.identity.scim.resources.*;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganizationEmail.UserEmailType;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganizationPhoneNumber.UserPhoneNumberType;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping(value = "/api/idm/SCIM/v2/Users")
public class ScimUserController {
    static final Logger _logger = LoggerFactory.getLogger(ScimUserController.class);
    @Autowired
    UserInfoService userInfoService;

    @Autowired
    GroupsService groupsService;

    @GetMapping(value = "/{id}")
    public ScimUser get(@PathVariable String id,
                        @RequestParam(required = false) String attributes,
                        HttpServletRequest request) {
        _logger.debug("ScimUser id {} , attributes {}", id, attributes);
        UserInfo userInfo = userInfoService.get(id);
        if (userInfo == null
                || !OpenApiTenant.require(request).equals(userInfo.getInstId())) {
            throw new NotFoundException("SCIM_USER_NOT_FOUND",
                    "User was not found: " + id);
        }
        return userInfo2ScimUser(userInfo);
    }

    @PostMapping
    public ScimUser create(@RequestBody ScimUser user,
                           @RequestParam(required = false) String attributes,
                           HttpServletRequest request,
                           UriComponentsBuilder builder) throws IOException {
        _logger.debug("ScimUser {} , attributes {}", user, attributes);
        UserInfo userInfo = scimUser2UserInfo(user);
        userInfo.setInstId(OpenApiTenant.require(request));
        userInfoService.insert(userInfo);
        return get(userInfo.getId(), attributes, request);
    }

    @PutMapping(value = "/{id}")
    public ScimUser replace(@PathVariable String id,
                            @RequestBody ScimUser user,
                            @RequestParam(required = false) String attributes,
                            HttpServletRequest request)
            throws IOException {
        _logger.debug("ScimUser {} , attributes {}", user, attributes);
        UserInfo existing = userInfoService.get(id);
        if (existing == null
                || !OpenApiTenant.require(request).equals(existing.getInstId())) {
            throw new NotFoundException("SCIM_USER_NOT_FOUND",
                    "User was not found: " + id);
        }
        UserInfo userInfo = scimUser2UserInfo(user);
        userInfo.setId(id);
        userInfo.setInstId(existing.getInstId());
        userInfoService.update(userInfo);
        return get(id, attributes, request);
    }

    @DeleteMapping(value = "/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void delete(@PathVariable final String id, HttpServletRequest request) {
        _logger.debug("ScimUser id {} ", id);
        UserInfo existing = userInfoService.get(id);
        if (existing == null
                || !OpenApiTenant.require(request).equals(existing.getInstId())) {
            throw new NotFoundException("SCIM_USER_NOT_FOUND",
                    "User was not found: " + id);
        }
        userInfoService.delete(id);
    }

    @GetMapping
    public ScimSearchResult<ScimUser> searchWithGet(@ModelAttribute ScimParameters requestParameters,
                                                    HttpServletRequest request) {
        return searchWithPost(requestParameters, request);
    }

    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimUser> searchWithPost(@ModelAttribute ScimParameters requestParameters,
                                                     HttpServletRequest request) {
        requestParameters.parse();
        _logger.debug("requestParameters {} ", requestParameters);
        UserInfo queryModel = new UserInfo();
        queryModel.setInstId(OpenApiTenant.require(request));
        queryModel.setPageSize(requestParameters.getCount());
        queryModel.calculate(requestParameters.getStartIndex());

        JpaPageResults<UserInfo> orgResults = userInfoService.fetchPageResults(queryModel);
        List<ScimUser> resultList = new ArrayList<ScimUser>();
        for (UserInfo user : orgResults.getRows()) {
            resultList.add(userInfo2ScimUser(user));
        }
        ScimSearchResult<ScimUser> scimSearchResult =
                new ScimSearchResult<ScimUser>(
                        resultList,
                        orgResults.getRecords(),
                        queryModel.getPageSize(),
                        requestParameters.getStartIndex());
        return scimSearchResult;
    }

    public ScimUser userInfo2ScimUser(UserInfo userInfo) {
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
                        userInfo.getHonorificSuffix()
                )
        );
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

        List<String> organizationsList = new ArrayList<String>();
        organizationsList.add(userInfo.getDepartmentId());
        scimUser.setOrganization(organizationsList);

        List<String> groupsList = new ArrayList<String>();
        List<ScimGroupRef> groups = new ArrayList<ScimGroupRef>();
        for (Groups group : groupsService.queryByUserId(userInfo.getId())) {
            groupsList.add(group.getId());
            groups.add(new ScimGroupRef(group.getId(), group.getGroupName()));

        }
        scimUser.setGroup(groupsList);
        scimUser.setGroups(groups);

        scimUser.setTimezone(userInfo.getTimeZone());
        scimUser.setLocale(userInfo.getLocale());
        scimUser.setPreferredLanguage(userInfo.getPreferredLanguage());
        scimUser.setActive(userInfo.getStatus() == ConstsStatus.ACTIVE);

        List<ScimUserEmail> emails = new ArrayList<ScimUserEmail>();
        if (StringUtils.isNotBlank(userInfo.getEmail())) {
            emails.add(new ScimUserEmail(userInfo.getEmail(), UserEmailType.OTHER, true));
        }
        if (StringUtils.isNotBlank(userInfo.getWorkEmail())) {
            emails.add(new ScimUserEmail(userInfo.getEmail(), UserEmailType.WORK, false));
        }
        if (StringUtils.isNotBlank(userInfo.getHomeEmail())) {
            emails.add(new ScimUserEmail(userInfo.getEmail(), UserEmailType.HOME, false));
        }

        if (emails.size() > 0) {
            scimUser.setEmails(emails);
        }

        List<ScimUserPhoneNumber> phoneNumbers = new ArrayList<ScimUserPhoneNumber>();
        if (StringUtils.isNotBlank(userInfo.getMobile())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getMobile(), UserPhoneNumberType.MOBILE, true));
        }
        if (StringUtils.isNotBlank(userInfo.getWorkPhoneNumber())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getWorkPhoneNumber(), UserPhoneNumberType.WORK, false));
        }

        if (StringUtils.isNotBlank(userInfo.getHomePhoneNumber())) {
            phoneNumbers.add(new ScimUserPhoneNumber(userInfo.getHomePhoneNumber(), UserPhoneNumberType.HOME, false));
        }

        if (phoneNumbers.size() > 0) {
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

    public UserInfo scimUser2UserInfo(ScimUser scimUser) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(scimUser.getId());
        userInfo.setUsername(scimUser.getUserName());
        return userInfo;
    }
}
