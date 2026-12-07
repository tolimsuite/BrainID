package cn.tolim.brainid.communal.data.idm.service;


import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

public interface UserInfoService extends IJpaService<UserInfo, String> {

    public boolean insert(UserInfo userInfo, boolean passwordEncoder);

    public boolean delete(UserInfo userInfo);

    public void accountUpdate(UserInfo userInfo);

    public UserInfo findUserRelated(String userId);

    public boolean updateGridList(String gridList, UserInfo userInfo);


    public void saveOrUpdate(UserInfo userInfo);

    public boolean updateProtectedApps(UserInfo userinfo);

    public UserInfo findByUsername(String username);

    public UserInfo findByUsernameAndInstId(String username, String instId);

    public UserInfo findByEmailMobile(String emailMobile);

    public UserInfo findByEmailMobileAndInstId(String emailMobile, String instId);

    public boolean clearAvatar(String userId);

    public ChangePassword passwordEncoder(UserInfo userInfo);

    public ChangePassword passwordEncoder(ChangePassword changePassword);

    public boolean changePassword(ChangePassword changePassword);

    public boolean changePassword(ChangePassword changePassword, boolean passwordPolicy);

    public String randomPassword();

    public boolean updateAppLoginPassword(UserInfo userinfo);


    public void locked(UserInfo userInfo);

    public void lockout(UserInfo userInfo);

    public void badPasswordCount(UserInfo userInfo);

    public void badPasswordCountReset(UserInfo userInfo);

    public boolean updateSharedSecret(UserInfo userInfo);

    public boolean advanceSharedCounter(UserInfo userInfo);

    public boolean updatePasswordQuestion(UserInfo userInfo);

    public boolean updateAuthnType(UserInfo userInfo);

    public boolean updateEmail(UserInfo userInfo);

    public boolean updateMobile(UserInfo userInfo);

    public int updateProfile(UserInfo userInfo);

    public boolean updateStatus(UserInfo userInfo);

}
