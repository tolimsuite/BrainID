package cn.tolim.brainid.communal.authentication.core;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;

public class SignPrincipal implements UserDetails {
    private static final long serialVersionUID = -110742975439268030L;
    UserInfo userInfo;

    UserDetails userDetails;

    String instId;
    String userId;

    String sessionId;

    int twoFactor;

    Set<GrantedAuthority> grantedAuthority;

    Set<GrantedAuthority> grantedAuthorityApps;

    boolean authenticated;

    boolean roleAdministrators;

    private boolean accountNonExpired;

    private boolean accountNonLocked;

    private boolean credentialsNonExpired;

    private boolean enabled;

    public SignPrincipal() {
    }

    public SignPrincipal(UserInfo userInfo) {
        this.userInfo = userInfo;
        this.userId = userInfo.getId();
        this.instId = userInfo.getInstId();
        this.authenticated = true;
        this.accountNonExpired = true;
        this.accountNonLocked = true;
        this.credentialsNonExpired = true;
        this.enabled = true;
    }

    public SignPrincipal(UserInfo userInfo, Session session) {
        this.userInfo = userInfo;
        this.userId = userInfo.getId();
        this.instId = userInfo.getInstId();
        this.authenticated = true;
        this.accountNonExpired = true;
        this.accountNonLocked = true;
        this.credentialsNonExpired = true;
        this.enabled = true;
        this.sessionId = session.getId();
        this.userInfo.setSessionId(session.getId());
    }

    public SignPrincipal(UserDetails userDetails) {
        this.userDetails = userDetails;
        this.authenticated = true;
    }

    public UserInfo getUserInfo() {
        return userInfo;
    }

    public void setUserInfo(UserInfo userInfo) {
        this.userInfo = userInfo;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return grantedAuthority;
    }

    public Set<GrantedAuthority> getGrantedAuthority() {
        return grantedAuthority;
    }

    public void setGrantedAuthority(Set<GrantedAuthority> grantedAuthority) {
        this.grantedAuthority = grantedAuthority;
    }

    public UserDetails getUserDetails() {
        return userDetails;
    }

    public void setUserDetails(UserDetails userDetails) {
        this.userDetails = userDetails;
    }

    public boolean isRoleAdministrators() {
        return roleAdministrators;
    }

    public void setRoleAdministrators(boolean roleAdministrators) {
        this.roleAdministrators = roleAdministrators;
    }

    @Override
    public boolean isAccountNonExpired() {
        return this.accountNonExpired;
    }

    @Override
    public boolean isAccountNonLocked() {
        return this.accountNonLocked;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return this.credentialsNonExpired;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getInstId() {
        return instId;
    }

    public String getUserId() {
        return userId;
    }

    @Override
    public boolean isEnabled() {
        return this.enabled;
    }

    public Set<GrantedAuthority> getGrantedAuthorityApps() {
        return grantedAuthorityApps;
    }

    public void setGrantedAuthorityApps(Set<GrantedAuthority> grantedAuthorityApps) {
        this.grantedAuthorityApps = grantedAuthorityApps;
    }

    @Override
    public String getUsername() {
        if (this.userInfo != null) {
            return this.userInfo.getUsername();
        } else {
            return this.userDetails.getUsername();
        }
    }

    @Override
    public String getPassword() {
        if (this.userInfo != null) {
            return this.userInfo.getPassword();
        } else {
            return this.userDetails.getPassword();
        }
    }

    public int getTwoFactor() {
        return twoFactor;
    }

    public void setTwoFactor(int twoFactor) {
        this.twoFactor = twoFactor;
    }

    public void clearTwoFactor() {
        this.twoFactor = 0;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Principal [username=");
        builder.append(getUsername());
        builder.append(", userInfo=");
        builder.append(userInfo);
        builder.append(", userDetails=");
        builder.append(userDetails);
        builder.append(", grantedAuthority=");
        builder.append(grantedAuthority);
        builder.append(", grantedAuthorityApps=");
        builder.append(grantedAuthorityApps);
        builder.append(", authenticated=");
        builder.append(authenticated);
        builder.append(", roleAdministrators=");
        builder.append(roleAdministrators);
        builder.append(", accountNonExpired=");
        builder.append(accountNonExpired);
        builder.append(", accountNonLocked=");
        builder.append(accountNonLocked);
        builder.append(", credentialsNonExpired=");
        builder.append(credentialsNonExpired);
        builder.append(", enabled=");
        builder.append(enabled);
        builder.append("]");
        return builder.toString();
    }

}
