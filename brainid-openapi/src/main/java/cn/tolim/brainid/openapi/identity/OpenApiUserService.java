package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
public class OpenApiUserService {

    private static final String SELECT_COLUMNS =
            "id, username, displayname, email, mobile, orgid, status, createddate";

    private final UserInfoService userInfoService;
    private final OrganizationsService organizationsService;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordPolicyValidatorService passwordPolicyValidatorService;
    private final UserCommandService userCommandService;
    private final ActorResolver actorResolver;

    public OpenApiUserService(UserInfoService userInfoService,
                              OrganizationsService organizationsService,
                              JdbcTemplate jdbcTemplate,
                              PasswordPolicyValidatorService passwordPolicyValidatorService,
                              UserCommandService userCommandService,
                              ActorResolver actorResolver) {
        this.userInfoService = userInfoService;
        this.organizationsService = organizationsService;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.userCommandService = userCommandService;
        this.actorResolver = actorResolver;
    }

    @Transactional(readOnly = true)
    public OpenApiPage<UserView> list(String instId, String userName, String email,
                                      String mobile, int page, int size) {
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        StringBuilder sql = new StringBuilder(
                "select " + SELECT_COLUMNS + " from brainid_userinfo where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (StringUtils.isNotBlank(userName)) {
            sql.append(" and username = ?");
            arguments.add(userName.trim());
        }
        if (StringUtils.isNotBlank(email)) {
            sql.append(" and email = ?");
            arguments.add(email.trim());
        }
        if (StringUtils.isNotBlank(mobile)) {
            sql.append(" and mobile = ?");
            arguments.add(mobile.trim());
        }
        long total = count(sql.toString(), arguments);
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        List<Object> pageArguments = new ArrayList<>(arguments);
        pageArguments.add(pageSize);
        pageArguments.add(OpenApiPage.offset(pageNumber, pageSize));
        List<UserView> items = jdbcTemplate.query(sql.toString(),
                OpenApiUserService::mapRow, pageArguments.toArray());
        return OpenApiPage.of(items, pageNumber, pageSize, total);
    }

    @Transactional(readOnly = true)
    public UserView get(String instId, String id) {
        return view(requireUser(instId, id));
    }

    @Transactional
    public UserView create(String instId, UserCreateRequest request) {
        String username = request.username().trim();
        if (userInfoService.findByUsername(username) != null) {
            throw new ConflictException("USER_USERNAME_CONFLICT",
                    "A user with this username already exists: " + username);
        }
        UserInfo user = new UserInfo();
        user.setId(WebContext.genId());
        user.setInstId(instId);
        user.setUsername(username);
        user.setPassword(resolvePassword(username, request.password()));
        user.setDisplayName(request.displayName());
        user.setEmail(request.email());
        user.setMobile(request.mobile());
        user.setStatus(status(request.active()));
        user.setCreatedDate(new Date());
        assignOrganization(user, instId, request.orgId());
        // The command path carries the credential in its event, so it must already be encoded.
        userInfoService.passwordEncoder(user);
        userCommandService.create(instId, user, actorResolver.resolve());
        return get(instId, user.getId());
    }

    @Transactional
    public UserView update(String instId, String id, UserUpdateRequest request) {
        UserInfo existing = requireUser(instId, id);
        UserInfo change = new UserInfo();
        change.setId(id);
        change.setInstId(instId);
        change.setDisplayName(request.displayName());
        change.setEmail(request.email());
        change.setMobile(request.mobile());
        if (request.active() != null) {
            change.setStatus(status(request.active()));
        }
        if (request.orgId() != null) {
            assignOrganization(change, instId, request.orgId());
        }
        change.setModifiedDate(new Date());
        userCommandService.update(instId, existing, change, actorResolver.resolve());
        return get(instId, id);
    }

    @Transactional
    public void delete(String instId, String id) {
        requireUser(instId, id);
        userCommandService.delete(instId, List.of(id), actorResolver.resolve());
    }

    private UserInfo requireUser(String instId, String id) {
        UserInfo user = userInfoService.get(id, instId);
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + id);
        }
        return user;
    }

    // A supplied password is subject to the configured policy; a generated one already satisfies it.
    private String resolvePassword(String username, String password) {
        if (StringUtils.isBlank(password)) {
            return userInfoService.randomPassword();
        }
        if (!passwordPolicyValidatorService.validator(new ChangePassword(username, password))) {
            throw new ValidationException("USER_PASSWORD_POLICY",
                    "The supplied password does not satisfy the password policy");
        }
        return password;
    }

    private void assignOrganization(UserInfo user, String instId, String orgId) {
        if (orgId == null) {
            return;
        }
        if (orgId.isBlank()) {
            user.setOrgId("");
            user.setDepartmentId("");
            return;
        }
        Organizations organization = organizationsService.get(orgId.trim(), instId);
        if (organization == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + orgId);
        }
        user.setOrgId(organization.getId());
        user.setDepartmentId(organization.getId());
    }

    private long count(String sql, List<Object> arguments) {
        Long total = jdbcTemplate.queryForObject("select count(*) from (" + sql + ") matched",
                Long.class, arguments.toArray());
        return total == null ? 0L : total;
    }

    private static UserView view(UserInfo user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.getMobile(),
                user.getOrgId(),
                user.getStatus() == ConstsStatus.ACTIVE,
                user.getStatus(),
                user.getCreatedDate());
    }

    private static UserView mapRow(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        int status = resultSet.getInt("status");
        return new UserView(
                resultSet.getString("id"),
                resultSet.getString("username"),
                resultSet.getString("displayname"),
                resultSet.getString("email"),
                resultSet.getString("mobile"),
                resultSet.getString("orgid"),
                status == ConstsStatus.ACTIVE,
                status,
                resultSet.getTimestamp("createddate"));
    }

    private static int status(Boolean active) {
        return active == null || active ? ConstsStatus.ACTIVE : ConstsStatus.INACTIVE;
    }
}