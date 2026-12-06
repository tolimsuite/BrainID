package cn.tolim.brainid.communal.authentication.core.realm;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.realm.ldap.LdapAuthenticationRealmService;
import cn.tolim.brainid.communal.authentication.core.session.SessionCategory;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.RoleGrantQuery;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import cn.tolim.brainid.communal.web.ip.Region;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public abstract class AbstractAuthenticationRealm {
    private static final Logger _logger = LoggerFactory.getLogger(AbstractAuthenticationRealm.class);

    protected JdbcTemplate jdbcTemplate;

    protected PasswordPolicyValidatorService passwordPolicyValidatorService;

    protected LoginService loginService;

    protected HistoryLoginService historyLoginService;

    protected UserInfoService userInfoService;

    protected LdapAuthenticationRealmService ldapAuthenticationRealmService;

    protected IpLocationParser ipLocationParser;

    public AbstractAuthenticationRealm() {

    }

    public AbstractAuthenticationRealm(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public PasswordPolicyValidatorService getPasswordPolicyValidatorService() {
        return passwordPolicyValidatorService;
    }

    public LoginService getLoginService() {
        return loginService;
    }

    public UserInfo loadUserInfo(String username, String password) {
        return loginService.find(username, password);
    }

    public UserInfo loadUserInfoById(String userId) {
        return loginService.findById(userId);
    }

    public abstract boolean passwordMatches(UserInfo userInfo, String password);

    public List<Groups> queryGroups(UserInfo userInfo) {
        return loginService.queryGroups(userInfo);
    }

    public Set<GrantedAuthority> grantAuthority(UserInfo userInfo) {
        Set<GrantedAuthority> grantedAuthority =
                new LinkedHashSet<>(loginService.grantAuthority(userInfo));
        // Group-granted roles must join the final authority set that consoles and tokens carry.
        for (RoleGrantQuery.RoleGrant role : RoleGrantQuery.grantedRoles(
                jdbcTemplate, userInfo.getInstId(), userInfo.getId())) {
            grantedAuthority.add(new SimpleGrantedAuthority(role.id()));
            if (role.roleCode() != null && role.roleCode().startsWith("ROLE_")) {
                grantedAuthority.add(new SimpleGrantedAuthority(role.roleCode()));
            }
        }
        _logger.debug("Granted authority : {}", grantedAuthority);
        return grantedAuthority;
    }

    public Set<GrantedAuthority> queryAuthorizedApps(
            UserInfo userInfo, boolean administrator) {
        return loginService.queryAuthorizedApps(userInfo, administrator);
    }

    public boolean insertLoginHistory(UserInfo userInfo, String type, String provider, String code, String message) {
        HistoryLogin historyLogin = new HistoryLogin();
        historyLogin.setSessionId(WebContext.genId());
        historyLogin.setSessionStatus(7);
        Authentication authentication = (Authentication) WebContext.getAttribute(WebConstants.AUTHENTICATION);
        if (authentication != null
                && authentication.getPrincipal() instanceof SignPrincipal) {
            historyLogin.setSessionStatus(1);
            historyLogin.setSessionId(userInfo.getSessionId());
        }

        _logger.debug("user session id is {} . ", historyLogin.getSessionId());

        userInfo.setLastLoginTime(new Date());
        userInfo.setLastLoginIp(WebContext.getRequestIpAddress());

        Browser browser = resolveBrowser();
        historyLogin.setBrowser(browser.getName());
        historyLogin.setPlatform(browser.getPlatform());
        historyLogin.setSourceIp(userInfo.getLastLoginIp());
        historyLogin.setProvider(provider);
        historyLogin.setCode(code);
        historyLogin.setLoginType(type);
        historyLogin.setMessage(message);
        historyLogin.setUserId(userInfo.getId());
        historyLogin.setUsername(userInfo.getUsername());
        historyLogin.setDisplayName(userInfo.getDisplayName());
        historyLogin.setInstId(userInfo.getInstId());
        historyLogin.setCategory(SessionCategory.SIGN);

        Region ipRegion = ipLocationParser.region(userInfo.getLastLoginIp());
        if (ipRegion != null) {
            historyLogin.setCountry(ipRegion.getCountry());
            historyLogin.setProvince(ipRegion.getProvince());
            historyLogin.setCity(ipRegion.getCity());
            historyLogin.setLocation(ipRegion.getAddr());
        }
        historyLoginService.login(historyLogin);

        if (WebConstants.LOGIN_RESULT.SUCCESS.equalsIgnoreCase(message)) {
            loginService.updateLastLogin(userInfo);
        }

        return true;
    }

    public Browser resolveBrowser() {
        Browser browser = new Browser();
        String userAgent = WebContext.getRequest().getHeader("User-Agent");
        String[] arrayUserAgent = null;
        if (userAgent.indexOf("MSIE") > 0) {
            arrayUserAgent = userAgent.split(";");
            browser.setName(arrayUserAgent[1].trim());
            browser.setPlatform(arrayUserAgent[2].trim());
        } else if (userAgent.indexOf("Trident") > 0) {
            arrayUserAgent = userAgent.split(";");
            browser.setName("MSIE/" + arrayUserAgent[3].split("\\)")[0]);

            browser.setPlatform(arrayUserAgent[0].split("\\(")[1]);
        } else if (userAgent.indexOf("Chrome") > 0) {
            arrayUserAgent = userAgent.split(" ");
            for (int i = 0; i < arrayUserAgent.length; i++) {
                if (arrayUserAgent[i].contains("Chrome")) {
                    browser.setName(arrayUserAgent[i].trim());
                    browser.setName(browser.getName().substring(0, browser.getName().indexOf('.')));
                }
            }
            browser.setPlatform((arrayUserAgent[1].substring(1) + " " + arrayUserAgent[2] + " "
                    + arrayUserAgent[3].substring(0, arrayUserAgent[3].length() - 1)).trim());
        } else if (userAgent.indexOf("Firefox") > 0) {
            arrayUserAgent = userAgent.split(" ");
            for (int i = 0; i < arrayUserAgent.length; i++) {
                if (arrayUserAgent[i].contains("Firefox")) {
                    browser.setName(arrayUserAgent[i].trim());
                    browser.setName(browser.getName().substring(0, browser.getName().indexOf('.')));
                }
            }
            browser.setPlatform((arrayUserAgent[1].substring(1) + " " + arrayUserAgent[2] + " "
                    + arrayUserAgent[3].substring(0, arrayUserAgent[3].length() - 1)).trim());

        }

        return browser;
    }

    public class Browser {

        private String platform;

        private String name;

        public String getPlatform() {
            return platform;
        }

        public void setPlatform(String platform) {
            this.platform = platform;
        }

        public String getName() {
            return name;
        }

        public void setName(String browser) {
            this.name = browser;
        }

    }

}
