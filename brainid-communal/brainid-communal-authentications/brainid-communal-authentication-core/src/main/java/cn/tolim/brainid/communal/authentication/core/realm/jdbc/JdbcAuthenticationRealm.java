package cn.tolim.brainid.communal.authentication.core.realm.jdbc;

import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.realm.ldap.LdapAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.realm.ldap.LdapAuthenticationRealmService;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

public class JdbcAuthenticationRealm extends AbstractAuthenticationRealm {
    private static final Logger _logger = LoggerFactory.getLogger(JdbcAuthenticationRealm.class);

    protected PasswordEncoder passwordEncoder;

    public JdbcAuthenticationRealm() {
        _logger.debug("init . ");
    }

    public JdbcAuthenticationRealm(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public JdbcAuthenticationRealm(
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidatorService passwordPolicyValidatorService,
            LoginService loginService,
            HistoryLoginService historyLoginService,
            UserInfoService userInfoService,
            IpLocationParser ipLocationParser,
            JdbcTemplate jdbcTemplate) {

        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.loginService = loginService;
        this.historyLoginService = historyLoginService;
        this.userInfoService = userInfoService;
        this.ipLocationParser = ipLocationParser;
        this.jdbcTemplate = jdbcTemplate;
    }

    public JdbcAuthenticationRealm(
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidatorService passwordPolicyValidatorService,
            LoginService loginService,
            HistoryLoginService historyLoginService,
            UserInfoService userInfoService,
            IpLocationParser ipLocationParser,
            JdbcTemplate jdbcTemplate,
            LdapAuthenticationRealmService ldapAuthenticationRealmService) {
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.loginService = loginService;
        this.historyLoginService = historyLoginService;
        this.userInfoService = userInfoService;
        this.ipLocationParser = ipLocationParser;
        this.jdbcTemplate = jdbcTemplate;
        this.ldapAuthenticationRealmService = ldapAuthenticationRealmService;
    }

    @Override
    public boolean passwordMatches(UserInfo userInfo, String password) {
        boolean passwordMatches = false;
        passwordMatches = passwordEncoder.matches(password, userInfo.getPassword());

        if (ldapAuthenticationRealmService != null) {
            try {
                LdapAuthenticationRealm ldapRealm = ldapAuthenticationRealmService.getByInstId(userInfo.getInstId());
                if (!passwordMatches && ldapRealm != null
                        && ldapRealm.isLdapSupport()
                        && userInfo.getIsLocked() == ConstsStatus.ACTIVE) {
                    passwordMatches = ldapRealm.passwordMatches(userInfo, password);
                    if (passwordMatches) {
                        ChangePassword changePassword = new ChangePassword(userInfo);
                        changePassword.setPassword(password);
                        userInfoService.changePassword(changePassword, false);
                    }
                }
            } catch (Exception e) {
                _logger.debug("passwordvalid Exception : {}", e.getMessage());
            }
        }
        _logger.debug("passwordvalid : {}", passwordMatches);
        if (!passwordMatches) {
            loginService.plusBadPasswordCount(userInfo);
            insertLoginHistory(userInfo, ConstsLoginType.LOCAL, "", "xe00000004", WebConstants.LOGIN_RESULT.PASSWORD_ERROE);
            CnfPasswordPolicy passwordPolicy = passwordPolicyValidatorService.getPasswordPolicy();
            if (userInfo.getBadPasswordCount() >= (passwordPolicy.getAttempts() / 2)) {
                throw new BadCredentialsException(
                        WebContext.getI18nValue("login.error.password.attempts",
                                new Object[]{
                                        userInfo.getBadPasswordCount() + 1,
                                        passwordPolicy.getAttempts(),
                                        passwordPolicy.getDuration()}));
            } else {
                throw new BadCredentialsException(WebContext.getI18nValue("login.error.password"));
            }
        }
        return passwordMatches;
    }

}
