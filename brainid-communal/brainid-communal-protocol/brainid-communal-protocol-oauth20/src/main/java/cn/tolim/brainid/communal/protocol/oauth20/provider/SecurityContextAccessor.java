package cn.tolim.brainid.communal.protocol.oauth20.provider;

import org.springframework.security.core.GrantedAuthority;

import java.util.Set;

public interface SecurityContextAccessor {

    boolean isUser();

    Set<GrantedAuthority> getAuthorities();

}
