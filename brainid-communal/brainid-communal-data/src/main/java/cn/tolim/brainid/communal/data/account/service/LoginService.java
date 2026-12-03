package cn.tolim.brainid.communal.data.account.service;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;
import java.util.Set;

public interface LoginService {

    public UserInfo find(String username, String password);

    public UserInfo findById(String userId);

    public List<UserInfo> findByUsername(String username, String password);

    public List<UserInfo> findByUsernameOrMobile(String username, String password);

    public List<UserInfo> findByUsernameOrMobileOrEmail(String username, String password);


    public boolean passwordPolicyValid(UserInfo userInfo);

    public void applyPasswordPolicy(UserInfo userInfo);

    public void lockUser(UserInfo userInfo);


    public void unlockUser(UserInfo userInfo);

    public void resetAttempts(UserInfo userInfo);

    public void plusBadPasswordCount(UserInfo userInfo);

    public void resetBadPasswordCount(UserInfo userInfo);

    public Set<GrantedAuthority> queryAuthorizedApps(UserInfo userInfo, boolean administrator);

    public List<Groups> queryGroups(UserInfo userInfo);

    public Set<GrantedAuthority> grantAuthority(UserInfo userInfo);


    public void updateLastLogin(UserInfo userInfo);
}
