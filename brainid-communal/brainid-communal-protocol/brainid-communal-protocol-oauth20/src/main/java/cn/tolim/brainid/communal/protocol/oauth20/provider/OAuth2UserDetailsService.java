package cn.tolim.brainid.communal.protocol.oauth20.provider;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Set;

public class OAuth2UserDetailsService implements UserDetailsService {
    private static final Logger _logger =
            LoggerFactory.getLogger(OAuth2UserDetailsService.class);

    LoginService loginRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserInfo userInfo;
        try {
            userInfo = loginRepository.find(username, "");
        } catch (NoSuchClientException e) {
            throw new UsernameNotFoundException(e.getMessage(), e);
        }

        String onlineTickitId = WebConstants.ONLINE_TICKET_PREFIX + "-" + java.util.UUID.randomUUID().toString().toLowerCase();

        SignPrincipal principal = new SignPrincipal(userInfo);
        Session onlineTicket = new Session(onlineTickitId);
        principal.setSessionId(onlineTicket.getId());

        Set<GrantedAuthority> grantedAuthoritys = loginRepository.grantAuthority(userInfo);
        principal.setAuthenticated(true);

        for (GrantedAuthority administratorsAuthority : AbstractAuthenticationProvider.grantedAdministratorsAuthoritys) {
            if (grantedAuthoritys.contains(administratorsAuthority)) {
                principal.setRoleAdministrators(true);
                _logger.trace("ROLE ADMINISTRATORS Authentication .");
            }
        }
        _logger.debug("Granted Authority " + grantedAuthoritys);

        principal.setGrantedAuthorityApps(grantedAuthoritys);

        return principal;
    }

    public void setLoginRepository(LoginService loginRepository) {
        this.loginRepository = loginRepository;
    }

}
