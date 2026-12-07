package cn.tolim.brainid.communal.data.idm.service.impl;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.mapper.UserInfoMapper;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.Date;


@Repository
public class UserInfoServiceImpl extends JpaServiceImpl<UserInfoMapper, UserInfo, String> implements UserInfoService {
    static final Logger _logger = LoggerFactory.getLogger(UserInfoServiceImpl.class);
    @Autowired
    PasswordPolicyValidatorService passwordPolicyValidatorService;
    AccountsService accountsService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private final boolean storeReciprocalPassword;

    public UserInfoServiceImpl(
            @Value("${brainid.crypto.reciprocal-store-user-password:false}")
            boolean storeReciprocalPassword) {
        this.storeReciprocalPassword = storeReciprocalPassword;
    }

    @Override
    public boolean insert(UserInfo userInfo) {
        this.passwordEncoder(userInfo);
        if (super.insert(userInfo)) {
            return true;
        }

        return false;
    }

    @Override
    public boolean insert(UserInfo userInfo, boolean passwordEncoder) {
        if (passwordEncoder) {
            this.passwordEncoder(userInfo);
        }
        if (super.insert(userInfo)) {
            return true;
        }

        return false;
    }

    @Override
    public boolean update(UserInfo userInfo) {
        userInfo.clearPassword();
        if (super.update(userInfo)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean delete(UserInfo userInfo) {
        if (super.delete(userInfo.getId())) {
            return true;
        }
        return false;
    }

    @Override
    public void accountUpdate(UserInfo userInfo) {
        if (userInfo.getStatus() != ConstsStatus.ACTIVE) {
            if (accountsService == null) {
                accountsService =
                        WebContext.getBean("accountsService", AccountsService.class);
            }
            Accounts queryAcount = new Accounts();
            queryAcount.setUserId(userInfo.getId());
            for (Accounts acount : accountsService.query(queryAcount)) {
                acount.setStatus(ConstsStatus.INACTIVE);
                accountsService.update(acount);
            }
        }
    }

    @Override
    public UserInfo findUserRelated(String userId) {
        UserInfo loadUserInfo = this.get(userId);
        loadUserInfo.setDepts(getMapper().findDeptsByUserId(userId));
        return loadUserInfo;
    }

    @Override
    public boolean updateGridList(String gridList, UserInfo userInfo) {
        if (gridList != null && !"".equals(gridList)) {
            try {
                userInfo.setGridList(Integer.parseInt(gridList));
            } catch (NumberFormatException e) {
                _logger.error("Invalid grid list for user {}: {}", userInfo.getId(), gridList, e);
                throw new IllegalArgumentException(
                        "Invalid grid list for user " + userInfo.getId() + ": " + gridList, e);
            }
            try {
                return getMapper().updateGridList(userInfo) > 0;
            } catch (DataAccessException e) {
                _logger.error("Failed to update grid list for user {}", userInfo.getId(), e);
                throw new IllegalStateException(
                        "Failed to update grid list for user " + userInfo.getId(), e);
            }
        }
        return true;
    }


    @Override
    public void saveOrUpdate(UserInfo userInfo) {
        UserInfo loadUserInfo = findOne(" username = ? and instid = ?",
                new Object[]{userInfo.getUsername(), userInfo.getInstId()},
                new int[]{Types.VARCHAR, Types.VARCHAR});
        if (loadUserInfo == null) {
            insert(userInfo);
        } else {
            userInfo.setId(loadUserInfo.getId());
            update(userInfo);
        }
    }

    @Override
    public boolean updateProtectedApps(UserInfo userinfo) {
        try {
            userinfo.setModifiedDate(new Date());
            return getMapper().updateProtectedApps(userinfo) > 0;
        } catch (DataAccessException e) {
            _logger.error("Failed to update protected apps for user {}", userinfo.getId(), e);
            throw new IllegalStateException(
                    "Failed to update protected apps for user " + userinfo.getId(), e);
        }
    }

    @Override
    public UserInfo findByUsername(String username) {
        return getMapper().findByUsername(username);
    }

    @Override
    public UserInfo findByEmailMobile(String emailMobile) {
        return getMapper().findByEmailMobile(emailMobile);
    }

    @Override
    public UserInfo findByEmailMobileAndInstId(String emailMobile, String instId) {
        return getMapper().findByEmailMobileAndInstId(emailMobile, instId);
    }

    @Override
    public boolean clearAvatar(String userId) {
        return getMapper().clearAvatar(userId) > 0;
    }

    @Override
    public ChangePassword passwordEncoder(UserInfo userInfo) {
        ChangePassword changePassword = null;
        if (StringUtils.isNotBlank(userInfo.getPassword())) {
            changePassword = new ChangePassword(userInfo);
            passwordEncoder(changePassword);
            userInfo.setPassword(changePassword.getPassword());
            userInfo.setDecipherable(changePassword.getDecipherable());
            userInfo.setPasswordLastSetTime(changePassword.getPasswordLastSetTime());
        } else {
            userInfo.setPassword(null);
            userInfo.setDecipherable(null);
        }
        return changePassword;
    }

    @Override
    public ChangePassword passwordEncoder(ChangePassword changePassword) {
        // An empty password means the existing credential must remain unchanged.
        if (StringUtils.isNotBlank(changePassword.getPassword())) {
            String password = passwordEncoder.encode(changePassword.getPassword());
            if (storeReciprocalPassword) {
                changePassword.setDecipherable(
                        PasswordReciprocal.getInstance().encode(changePassword.getPassword()));
            } else {
                changePassword.setDecipherable(null);
            }
            changePassword.setPassword(password);
            changePassword.setPasswordLastSetTime(new Date());

        } else {
            changePassword.setPassword(null);
            changePassword.setDecipherable(null);
        }
        return changePassword;
    }

    @Override
    public boolean changePassword(ChangePassword changePassword) {
        try {
            WebContext.setAttribute(PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT, "");
            UserInfo userInfo = this.findByUsername(changePassword.getUsername());
            if (userInfo == null) {
                throw new NotFoundException(
                        "USER_NOT_FOUND",
                        "User not found while changing password: " + changePassword.getUsername());
            }
            if (changePassword.getPassword().equals(changePassword.getConfirmPassword())) {
                if (StringUtils.isNotBlank(changePassword.getOldPassword()) &&
                        passwordEncoder.matches(changePassword.getOldPassword(), userInfo.getPassword())) {
                    if (changePassword(changePassword, true)) {
                        return true;
                    }
                    return false;
                } else {
                    if (StringUtils.isNotBlank(changePassword.getOldPassword()) &&
                            passwordEncoder.matches(changePassword.getPassword(), userInfo.getPassword())) {
                        WebContext.setAttribute(PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT,
                                WebContext.getI18nValue("PasswordPolicy.OLD_PASSWORD_MATCH"));
                    } else {
                        WebContext.setAttribute(PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT,
                                WebContext.getI18nValue("PasswordPolicy.OLD_PASSWORD_NOT_MATCH"));
                    }
                }
            } else {
                WebContext.setAttribute(PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT,
                        WebContext.getI18nValue("PasswordPolicy.CONFIRMPASSWORD_NOT_MATCH"));
            }
        } catch (DataAccessException e) {
            _logger.error(
                    "Failed to change password for user {}", changePassword.getUsername(), e);
            throw new IllegalStateException(
                    "Failed to change password for user " + changePassword.getUsername(), e);
        }

        return false;
    }

    @Override
    public boolean changePassword(ChangePassword changePassword, boolean passwordPolicy) {
        try {
            if (passwordPolicy && !passwordPolicyValidatorService.validator(changePassword)) {
                return false;
            }

            changePassword = passwordEncoder(changePassword);

            return getMapper().changePassword(changePassword) > 0;

        } catch (DataAccessException e) {
            _logger.error(
                    "Failed to persist password change for user {}", changePassword.getUsername(), e);
            throw new IllegalStateException(
                    "Failed to persist password change for user " + changePassword.getUsername(), e);
        }
    }

    @Override
    public String randomPassword() {
        return passwordPolicyValidatorService.generateRandomPassword();
    }

    @Override
    public boolean updateAppLoginPassword(UserInfo userinfo) {
        try {
            userinfo.setModifiedDate(new Date());
            return getMapper().updateAppLoginPassword(userinfo) > 0;
        } catch (DataAccessException e) {
            _logger.error("Failed to update app login password for user {}", userinfo.getId(), e);
            throw new IllegalStateException(
                    "Failed to update app login password for user " + userinfo.getId(), e);
        }
    }


    @Override
    public void locked(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                userInfo.setIsLocked(ConstsStatus.LOCK);
                getMapper().updateLocked(userInfo);
            }
        } catch (DataAccessException e) {
            _logger.error("Failed to lock user {}", userInfo == null ? null : userInfo.getId(), e);
            throw new IllegalStateException(
                    "Failed to lock user " + (userInfo == null ? null : userInfo.getId()), e);
        }
    }

    @Override
    public void lockout(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                userInfo.setIsLocked(ConstsStatus.ACTIVE);
                userInfo.setBadPasswordCount(0);
                getMapper().updateLockout(userInfo);
            }
        } catch (DataAccessException e) {
            _logger.error("Failed to unlock user {}", userInfo == null ? null : userInfo.getId(), e);
            throw new IllegalStateException(
                    "Failed to unlock user " + (userInfo == null ? null : userInfo.getId()), e);
        }
    }

    @Override
    public void badPasswordCount(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                int updateBadPWDCount = userInfo.getBadPasswordCount() + 1;
                userInfo.setBadPasswordCount(updateBadPWDCount);
                getMapper().badPasswordCount(userInfo);
            }
        } catch (DataAccessException e) {
            _logger.error(
                    "Failed to increment bad password count for user {}",
                    userInfo == null ? null : userInfo.getId(),
                    e);
            throw new IllegalStateException(
                    "Failed to increment bad password count for user "
                            + (userInfo == null ? null : userInfo.getId()), e);
        }
    }

    @Override
    public void badPasswordCountReset(UserInfo userInfo) {
        try {
            if (userInfo != null && StringUtils.isNotEmpty(userInfo.getId())) {
                getMapper().badPasswordCountReset(userInfo);
            }
        } catch (DataAccessException e) {
            _logger.error(
                    "Failed to reset bad password count for user {}",
                    userInfo == null ? null : userInfo.getId(),
                    e);
            throw new IllegalStateException(
                    "Failed to reset bad password count for user "
                            + (userInfo == null ? null : userInfo.getId()), e);
        }
    }

    @Override
    public boolean updateSharedSecret(UserInfo userInfo) {
        return getMapper().updateSharedSecret(userInfo) > 0;
    }

    @Override
    public boolean advanceSharedCounter(UserInfo userInfo) {
        return getMapper().advanceSharedCounter(userInfo) > 0;
    }

    @Override
    public boolean updatePasswordQuestion(UserInfo userInfo) {
        return getMapper().updatePasswordQuestion(userInfo) > 0;
    }

    @Override
    public boolean updateAuthnType(UserInfo userInfo) {
        return getMapper().updateAuthnType(userInfo) > 0;
    }

    @Override
    public boolean updateEmail(UserInfo userInfo) {
        return getMapper().updateEmail(userInfo) > 0;
    }

    @Override
    public boolean updateMobile(UserInfo userInfo) {
        return getMapper().updateMobile(userInfo) > 0;
    }

    @Override
    public int updateProfile(UserInfo userInfo) {
        return getMapper().updateProfile(userInfo);
    }

    @Override
    public boolean updateStatus(UserInfo userInfo) {
        return getMapper().updateStatus(userInfo) > 0;
    }

    @Override
    public UserInfo findByUsernameAndInstId(String username, String instId) {
        return getMapper().findByUsernameAndInstId(username, instId);
    }

}
