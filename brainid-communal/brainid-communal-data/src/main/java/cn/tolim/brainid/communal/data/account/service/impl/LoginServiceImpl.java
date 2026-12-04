package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.core.constant.auth.ConstsPasswordSetType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsRoles;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.joda.time.DateTime;
import org.joda.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Repository
public class LoginServiceImpl implements LoginService {
    private static final Logger _logger = LoggerFactory.getLogger(LoginServiceImpl.class);

    private static final String LOGIN_USERINFO_UPDATE_STATEMENT = "update brainid_userinfo set badpasswordcount = 0 , logincount = logincount + 1 , lastlogintime = ?  , lastloginip = ? , online = "
            + UserInfo.ONLINE.ONLINE + "  where id = ?";

    private static final String GROUPS_SELECT_STATEMENT = "select distinct g.id,g.groupcode,g.groupname from brainid_userinfo u,brainid_groups g,brainid_group_member gm where u.id = ?  and u.id=gm.memberid and gm.groupid=g.id ";

    private static final String DEFAULT_USERINFO_SELECT_STATEMENT = "select * from  brainid_userinfo where username = ? ";

    private static final String DEFAULT_USERINFO_SELECT_STATEMENT_BY_ID = "select * from  brainid_userinfo where id = ? ";

    private static final String DEFAULT_USERINFO_SELECT_STATEMENT_USERNAME_MOBILE = "select * from  brainid_userinfo where (username = ? or mobile = ?)";

    private static final String DEFAULT_USERINFO_SELECT_STATEMENT_USERNAME_MOBILE_EMAIL = "select * from  brainid_userinfo where (username = ? or mobile = ? or email = ?) ";

    private static final String DEFAULT_MYAPPS_SELECT_STATEMENT = """
            select distinct app.id, app.appname
            from brainid_apps app
            where app.instid = ?
              and app.status = 1
              and exists (
                  select 1
                  from brainid_userinfo u
                  where u.id = ?
                    and u.instid = app.instid
                    and u.status = 1
              )
              and (
                  upper(app.accessmode) = 'OPEN'
                  or exists (
                      select 1
                      from brainid_access gp
                      where gp.appid = app.id
                        and gp.instid = app.instid
                        and gp.status = 1
                        and (
                            gp.subject_type = 'ALL'
                            or (gp.subject_type = 'USER' and gp.subject_id = ?)
                            or (gp.subject_type = 'GROUP' and exists (
                                select 1
                                from brainid_groups g
                                where g.id = gp.subject_id
                                  and g.instid = gp.instid
                                  and g.status = 1
                                  and (
                                      g.groupcode = 'ROLE_ALL_USER'
                                      or exists (
                                          select 1
                                          from brainid_group_member gm
                                          where gm.instid = gp.instid
                                            and gm.groupid = g.id
                                            and gm.memberid = ?
                                            and gm.type in ('USER', 'USER-DYNAMIC')
                                      )
                                  )
                            ))
                            or (gp.subject_type = 'ORG' and exists (
                                select 1
                                from brainid_organizations o
                                join brainid_organizations t
                                  on t.id = gp.subject_id
                                 and t.instid = gp.instid
                                where o.id = ?
                                  and o.instid = gp.instid
                                  and t.status = 1
                                  and (
                                      o.id = t.id
                                      or (gp.include_descendants = 1
                                          and t.codepath is not null
                                          and rtrim(t.codepath, '/') <> ''
                                          and (
                                              o.codepath = rtrim(t.codepath, '/')
                                              or o.codepath like rtrim(t.codepath, '/') || '/%'
                                          ))
                                  )
                            ))
                        )
                  )
              )
            order by app.id
            """;

    private static final String ADMINISTRATOR_MYAPPS_SELECT_STATEMENT = """
            select app.id, app.appname
            from brainid_apps app
            where app.instid = ?
              and app.status = 1
              and exists (
                  select 1
                  from brainid_userinfo u
                  where u.id = ?
                    and u.instid = app.instid
                    and u.status = 1
              )
            order by app.id
            """;
    public static int LOGIN_ATTRIBUTE_TYPE = 3;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    UserInfoService userInfoService;
    @Autowired
    CnfPasswordPolicyService cnfPasswordPolicyService;
    @Value("${brainid.authz.app-access.admin-bypass:true}")
    boolean administratorBypass = true;

    public LoginServiceImpl() {

    }

    @Override
    public UserInfo find(String username, String password) {
        List<UserInfo> listUserInfo = null;
        if (LOGIN_ATTRIBUTE_TYPE == 1) {
            listUserInfo = findByUsername(username, password);
        } else if (LOGIN_ATTRIBUTE_TYPE == 2) {
            listUserInfo = findByUsernameOrMobile(username, password);
        } else if (LOGIN_ATTRIBUTE_TYPE == 3) {
            listUserInfo = findByUsernameOrMobileOrEmail(username, password);
        }
        _logger.debug("load UserInfo : {}", listUserInfo);
        if (CollectionUtils.isEmpty(listUserInfo)) {
            return null;
        }
        if (listUserInfo.size() > 1) {
            // Refuse ambiguous cross-tenant lookups instead of guessing the first row.
            _logger.error("Ambiguous login lookup for account '{}' returned {} users; "
                    + "authentication is refused", username, listUserInfo.size());
            return null;
        }
        return listUserInfo.get(0);
    }

    @Override
    public List<UserInfo> findByUsername(String username, String password) {
        return jdbcTemplate.query(
                DEFAULT_USERINFO_SELECT_STATEMENT,
                new UserInfoRowMapper(),
                username
        );
    }

    @Override
    public List<UserInfo> findByUsernameOrMobile(String username, String password) {
        return jdbcTemplate.query(
                DEFAULT_USERINFO_SELECT_STATEMENT_USERNAME_MOBILE,
                new UserInfoRowMapper(),
                username, username
        );
    }

    @Override
    public List<UserInfo> findByUsernameOrMobileOrEmail(String username, String password) {
        return jdbcTemplate.query(
                DEFAULT_USERINFO_SELECT_STATEMENT_USERNAME_MOBILE_EMAIL,
                new UserInfoRowMapper(),
                username, username, username
        );
    }


    @Override
    public boolean passwordPolicyValid(UserInfo userInfo) {

        CnfPasswordPolicy passwordPolicy = cnfPasswordPolicyService.getPasswordPolicy();

        DateTime currentdateTime = new DateTime();
        if (userInfo.getBadPasswordCount() >= passwordPolicy.getAttempts() && userInfo.getBadPasswordTime() != null) {
            _logger.debug("login Attempts is {} , bad Password Time {}", userInfo.getBadPasswordCount(), userInfo.getBadPasswordTime());

            Duration duration = new Duration(new DateTime(userInfo.getBadPasswordTime()), currentdateTime);
            int intDuration = Integer.parseInt(duration.getStandardMinutes() + "");
            _logger.debug("bad Password duration {} , " +
                            "password policy Duration {} , " +
                            "validate result {}",
                    intDuration,
                    passwordPolicy.getDuration(),
                    (intDuration > passwordPolicy.getDuration())
            );
            if (intDuration >= passwordPolicy.getDuration()) {
                _logger.debug("resetAttempts ...");
                resetAttempts(userInfo);
            } else {
                lockUser(userInfo);
                throw new BadCredentialsException(
                        WebContext.getI18nValue("login.error.attempts",
                                new Object[]{userInfo.getBadPasswordCount(), passwordPolicy.getDuration()})
                );
            }
        }

        if (userInfo.getIsLocked() == ConstsStatus.LOCK) {
            throw new BadCredentialsException(
                    userInfo.getUsername() + " " +
                            WebContext.getI18nValue("login.error.locked")
            );
        }
        if (userInfo.getStatus() != ConstsStatus.ACTIVE) {
            throw new BadCredentialsException(
                    userInfo.getUsername() +
                            WebContext.getI18nValue("login.error.inactive")
            );
        }

        return true;
    }

    @Override
    public void applyPasswordPolicy(UserInfo userInfo) {
        CnfPasswordPolicy passwordPolicy = cnfPasswordPolicyService.getPasswordPolicy();

        DateTime currentdateTime = new DateTime();
        if (userInfo.getLoginCount() <= 0) {
            WebContext.getSession().setAttribute(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE,
                    ConstsPasswordSetType.INITIAL_PASSWORD);
        }

        if (userInfo.getPasswordSetType() != ConstsPasswordSetType.PASSWORD_NORMAL) {
            WebContext.getSession().setAttribute(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE,
                    userInfo.getPasswordSetType());
            return;
        } else {
            WebContext.getSession().setAttribute(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE,
                    ConstsPasswordSetType.PASSWORD_NORMAL);
        }

        if (passwordPolicy.getExpiration() > 0 && userInfo.getPasswordLastSetTime() != null) {
            _logger.info("last password set date {}", userInfo.getPasswordLastSetTime());
            Duration duration = new Duration(new DateTime(userInfo.getPasswordLastSetTime()), currentdateTime);
            int intDuration = Integer.parseInt(duration.getStandardDays() + "");
            _logger.debug("password Last Set duration day {} , " +
                            "password policy Expiration {} , " +
                            "validate result {}",
                    intDuration,
                    passwordPolicy.getExpiration(),
                    intDuration <= passwordPolicy.getExpiration()
            );
            if (intDuration > passwordPolicy.getExpiration()) {
                WebContext.getSession().setAttribute(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE,
                        ConstsPasswordSetType.PASSWORD_EXPIRED);
            }
        }

        resetBadPasswordCount(userInfo);
    }

    @Override
    public void lockUser(UserInfo userInfo) {
        try {
            if (userInfo != null
                    && StringUtils.isNotEmpty(userInfo.getId())
                    && userInfo.getIsLocked() == ConstsStatus.ACTIVE) {
                userInfo.setIsLocked(ConstsStatus.LOCK);
                userInfoService.locked(userInfo);
            }
        } catch (Exception e) {
            _logger.error("lockUser Exception", e);
        }
    }


    @Override
    public void unlockUser(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                userInfo.setIsLocked(ConstsStatus.ACTIVE);
                userInfoService.lockout(userInfo);
            }
        } catch (Exception e) {
            _logger.error("unlockUser Exception", e);
        }
    }

    @Override
    public void resetAttempts(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                userInfo.setIsLocked(ConstsStatus.ACTIVE);
                userInfo.setBadPasswordCount(0);
                userInfoService.badPasswordCountReset(userInfo);
            }
        } catch (Exception e) {
            _logger.error("resetAttempts Exception", e);
        }
    }

    private void setBadPasswordCount(String userId, int badPasswordCount) {
        try {
            UserInfo user = new UserInfo();
            user.setId(userId);
            user.setBadPasswordCount(badPasswordCount);
            userInfoService.badPasswordCount(user);
        } catch (Exception e) {
            _logger.error("setBadPasswordCount Exception", e);
        }
    }

    @Override
    public void plusBadPasswordCount(UserInfo userInfo) {
        if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
            setBadPasswordCount(userInfo.getId(), userInfo.getBadPasswordCount());
            CnfPasswordPolicy passwordPolicy = cnfPasswordPolicyService.getPasswordPolicy();
            if (userInfo.getBadPasswordCount() >= passwordPolicy.getAttempts()) {
                _logger.debug("Bad Password Count {} , Max Attempts {}",
                        userInfo.getBadPasswordCount() + 1, passwordPolicy.getAttempts());
                this.lockUser(userInfo);
            }
        }
    }

    @Override
    public void resetBadPasswordCount(UserInfo userInfo) {
        if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId()) && userInfo.getBadPasswordCount() > 0) {
            setBadPasswordCount(userInfo.getId(), 0);
        }
    }

    @Override
    public Set<GrantedAuthority> queryAuthorizedApps(UserInfo userInfo, boolean administrator) {
        if (userInfo == null
                || StringUtils.isBlank(userInfo.getId())
                || StringUtils.isBlank(userInfo.getInstId())
                || userInfo.getStatus() != ConstsStatus.ACTIVE) {
            return Set.of();
        }

        boolean bypass = administrator && administratorBypass;
        List<GrantedAuthority> listAuthorizedApps;
        if (bypass) {
            listAuthorizedApps = jdbcTemplate.query(
                    ADMINISTRATOR_MYAPPS_SELECT_STATEMENT,
                    new RowMapper<GrantedAuthority>() {
                        @Override
                        public GrantedAuthority mapRow(ResultSet rs, int rowNum)
                                throws SQLException {
                            return new SimpleGrantedAuthority(rs.getString("id"));
                        }
                    },
                    userInfo.getInstId(),
                    userInfo.getId());
        } else {
            listAuthorizedApps = jdbcTemplate.query(
                    DEFAULT_MYAPPS_SELECT_STATEMENT,
                    new RowMapper<GrantedAuthority>() {
                        @Override
                        public GrantedAuthority mapRow(ResultSet rs, int rowNum)
                                throws SQLException {
                            return new SimpleGrantedAuthority(rs.getString("id"));
                        }
                    },
                    userInfo.getInstId(),
                    userInfo.getId(),
                    userInfo.getId(),
                    userInfo.getId(),
                    userInfo.getDepartmentId());
        }

        Set<GrantedAuthority> authorizedApps = new LinkedHashSet<>();
        for (GrantedAuthority grantedAuthority : listAuthorizedApps) {
            authorizedApps.add(grantedAuthority);
        }
        _logger.debug("Authorized Apps  {}", authorizedApps);
        return authorizedApps;
    }

    @Override
    public List<Groups> queryGroups(UserInfo userInfo) {
        List<Groups> listRoles = jdbcTemplate.query(GROUPS_SELECT_STATEMENT, new RowMapper<Groups>() {
            @Override
            public Groups mapRow(ResultSet rs, int rowNum) throws SQLException {
                return new Groups(rs.getString("id"), rs.getString("groupcode"), rs.getString("groupname"), 0);
            }
        }, userInfo.getId());

        _logger.debug("list Roles  {}", listRoles);
        return listRoles;
    }

    @Override
    public Set<GrantedAuthority> grantAuthority(UserInfo userInfo) {
        List<Groups> listGroups = queryGroups(userInfo);

        Set<GrantedAuthority> grantedAuthority = new HashSet<>();
        grantedAuthority.add(ConstsRoles.ROLE_USER);
        grantedAuthority.add(ConstsRoles.ROLE_ALL_USER);
        grantedAuthority.add(ConstsRoles.ROLE_ORDINARY_USER);
        for (Groups group : listGroups) {
            grantedAuthority.add(new SimpleGrantedAuthority(group.getId()));
            if (group.getGroupCode().startsWith("ROLE_")
                    && !grantedAuthority.contains(new SimpleGrantedAuthority(group.getGroupCode()))) {
                grantedAuthority.add(new SimpleGrantedAuthority(group.getGroupCode()));
            }
        }
        _logger.debug("Authority : {}", grantedAuthority);

        return grantedAuthority;
    }


    @Override
    public void updateLastLogin(UserInfo userInfo) {
        jdbcTemplate.update(LOGIN_USERINFO_UPDATE_STATEMENT,
                new Object[]{
                        userInfo.getLastLoginTime(),
                        userInfo.getLastLoginIp(),
                        userInfo.getId()
                },
                new int[]{Types.TIMESTAMP, Types.VARCHAR, Types.VARCHAR});
    }

    @Override
    public UserInfo findById(String userId) {
        List<UserInfo> listUserInfo = jdbcTemplate.query(
                DEFAULT_USERINFO_SELECT_STATEMENT_BY_ID,
                new UserInfoRowMapper(),
                userId
        );
        return (CollectionUtils.isNotEmpty(listUserInfo) ? listUserInfo.get(0) : null);
    }

    public class UserInfoRowMapper implements RowMapper<UserInfo> {
        @Override
        public UserInfo mapRow(ResultSet rs, int rowNum) throws SQLException {

            UserInfo userInfo = new UserInfo();
            userInfo.setId(rs.getString("id"));
            userInfo.setUsername(rs.getString("username"));
            userInfo.setPassword(rs.getString("password"));
            userInfo.setSharedSecret(rs.getString("sharedsecret"));
            userInfo.setSharedCounter(rs.getString("sharedcounter"));
            userInfo.setDecipherable(rs.getString("decipherable"));
            userInfo.setWindowsAccount(rs.getString("windowsaccount"));
            userInfo.setUserType(rs.getString("usertype"));

            userInfo.setDisplayName(rs.getString("displayname"));
            userInfo.setNickName(rs.getString("nickname"));
            userInfo.setNameZhSpell(rs.getString("namezhspell"));
            userInfo.setNameZhShortSpell(rs.getString("namezhshortspell"));
            userInfo.setGivenName(rs.getString("givenname"));
            userInfo.setMiddleName(rs.getString("middlename"));
            userInfo.setFamilyName(rs.getString("familyname"));
            userInfo.setHonorificPrefix(rs.getString("honorificprefix"));
            userInfo.setHonorificSuffix(rs.getString("honorificsuffix"));
            userInfo.setFormattedName(rs.getString("formattedname"));

            userInfo.setGender(rs.getInt("gender"));
            userInfo.setBirthDate(rs.getString("birthdate"));
            userInfo.setPicture(rs.getBytes("picture"));
            userInfo.setMarried(rs.getInt("married"));
            userInfo.setIdType(rs.getInt("idtype"));
            userInfo.setIdCardNo(rs.getString("idcardno"));
            userInfo.setWebSite(rs.getString("website"));

            userInfo.setAuthnType(rs.getInt("authntype"));
            userInfo.setMobile(rs.getString("mobile"));
            userInfo.setMobileVerified(rs.getInt("mobileverified"));
            userInfo.setEmail(rs.getString("email"));
            userInfo.setEmailVerified(rs.getInt("emailverified"));
            userInfo.setPasswordQuestion(rs.getString("passwordquestion"));
            userInfo.setPasswordAnswer(rs.getString("passwordanswer"));

            userInfo.setAppLoginAuthnType(rs.getInt("apploginauthntype"));
            userInfo.setAppLoginPassword(rs.getString("apploginpassword"));
            userInfo.setProtectedApps(rs.getString("protectedapps"));

            userInfo.setPasswordLastSetTime(rs.getTimestamp("passwordlastsettime"));
            userInfo.setPasswordSetType(rs.getInt("passwordsettype"));
            userInfo.setBadPasswordCount(rs.getInt("badpasswordcount"));
            userInfo.setBadPasswordTime(rs.getTimestamp("badpasswordtime"));
            userInfo.setUnLockTime(rs.getTimestamp("unlocktime"));
            userInfo.setIsLocked(rs.getInt("islocked"));
            userInfo.setLastLoginTime(rs.getTimestamp("lastlogintime"));
            userInfo.setLastLoginIp(rs.getString("lastloginip"));
            userInfo.setLastLogoffTime(rs.getTimestamp("lastlogofftime"));
            userInfo.setLoginCount(rs.getInt("logincount"));
            userInfo.setRegionHistory(rs.getString("regionhistory"));
            userInfo.setPasswordHistory(rs.getString("passwordhistory"));

            userInfo.setTimeZone(rs.getString("timezone"));
            userInfo.setLocale(rs.getString("locale"));
            userInfo.setPreferredLanguage(rs.getString("preferredlanguage"));

            userInfo.setWorkEmail(rs.getString("workemail"));
            userInfo.setWorkPhoneNumber(rs.getString("workphonenumber"));
            userInfo.setWorkCountry(rs.getString("workcountry"));
            userInfo.setWorkRegion(rs.getString("workregion"));
            userInfo.setWorkLocality(rs.getString("worklocality"));
            userInfo.setWorkStreetAddress(rs.getString("workstreetaddress"));
            userInfo.setWorkAddressFormatted(rs.getString("workaddressformatted"));
            userInfo.setWorkPostalCode(rs.getString("workpostalcode"));
            userInfo.setWorkFax(rs.getString("workfax"));

            userInfo.setHomeEmail(rs.getString("homeemail"));
            userInfo.setHomePhoneNumber(rs.getString("homephonenumber"));
            userInfo.setHomeCountry(rs.getString("homecountry"));
            userInfo.setHomeRegion(rs.getString("homeregion"));
            userInfo.setHomeLocality(rs.getString("homelocality"));
            userInfo.setHomeStreetAddress(rs.getString("homestreetaddress"));
            userInfo.setHomeAddressFormatted(rs.getString("homeaddressformatted"));
            userInfo.setHomePostalCode(rs.getString("homepostalcode"));
            userInfo.setHomeFax(rs.getString("homefax"));

            userInfo.setEmployeeNumber(rs.getString("employeenumber"));
            userInfo.setDivision(rs.getString("division"));
            userInfo.setCostCenter(rs.getString("costcenter"));
            userInfo.setOrganization(rs.getString("organization"));
            userInfo.setDepartmentId(rs.getString("departmentid"));
            userInfo.setDepartment(rs.getString("department"));
            userInfo.setJobTitle(rs.getString("jobtitle"));
            userInfo.setJobLevel(rs.getString("joblevel"));
            userInfo.setManagerId(rs.getString("managerid"));
            userInfo.setManager(rs.getString("manager"));
            userInfo.setAssistantId(rs.getString("assistantid"));
            userInfo.setAssistant(rs.getString("assistant"));
            userInfo.setEntryDate(rs.getString("entrydate"));
            userInfo.setQuitDate(rs.getString("quitdate"));
            userInfo.setStartWorkDate(rs.getString("startworkdate"));

            userInfo.setExtraAttribute(rs.getString("extraattribute"));

            userInfo.setCreatedBy(rs.getString("createdby"));
            userInfo.setCreatedDate(rs.getTimestamp("createddate"));
            userInfo.setModifiedBy(rs.getString("modifiedby"));
            userInfo.setModifiedDate(rs.getTimestamp("modifieddate"));

            userInfo.setStatus(rs.getInt("status"));
            userInfo.setGridList(rs.getInt("gridlist"));
            userInfo.setDescription(rs.getString("description"));
            userInfo.setTheme(rs.getString("theme"));
            userInfo.setInstId(rs.getString("instid"));
            if (userInfo.getTheme() == null || "".equalsIgnoreCase(userInfo.getTheme())) {
                userInfo.setTheme("default");
            }

            return userInfo;
        }
    }
}
