package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class UcAppPasswordService {

    private static final int MAX_PROTECTED_APPS = 100;

    private final UserInfoService userInfoService;
    private final PasswordEncoder passwordEncoder;
    private final AppsService appsService;

    public UcAppPasswordService(UserInfoService userInfoService,
                                PasswordEncoder passwordEncoder,
                                AppsService appsService) {
        this.userInfoService = userInfoService;
        this.passwordEncoder = passwordEncoder;
        this.appsService = appsService;
    }

    public UcAppPasswordViews.AppPasswordStatus status(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        return new UcAppPasswordViews.AppPasswordStatus(
                StringUtils.isNotBlank(user.getAppLoginPassword()),
                splitProtectedApps(user.getProtectedApps()));
    }

    @Transactional
    public UcAppPasswordViews.AppPasswordStatus set(UserInfo currentUser, UcAppPasswordViews.SetRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ValidationException("APP_PASSWORD_CONFIRM_MISMATCH",
                    "The application password and its confirmation do not match");
        }
        UserInfo user = reload(currentUser);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new ValidationException("APP_PASSWORD_OLD_INVALID",
                    "The account password is incorrect");
        }
        String encoded = PasswordReciprocal.getInstance().encode(request.newPassword());
        user.setAppLoginPassword(encoded);
        updateAppPassword(user, encoded);
        currentUser.setAppLoginPassword(encoded);
        return status(currentUser);
    }

    @Transactional
    public UcAppPasswordViews.AppPasswordStatus clear(UserInfo currentUser) {
        UserInfo user = reload(currentUser);
        user.setAppLoginPassword("");
        updateAppPassword(user, "");
        currentUser.setAppLoginPassword("");
        return status(currentUser);
    }

    @Transactional
    public UcAppPasswordViews.AppPasswordStatus updateProtectedApps(UserInfo currentUser,
                                                         UcAppPasswordViews.ProtectedAppsRequest request) {
        UserInfo user = reload(currentUser);
        Set<String> requested = new LinkedHashSet<>(request.appIds());
        if (requested.size() > MAX_PROTECTED_APPS) {
            throw new ValidationException("APP_PROTECTED_LIMIT",
                    "At most " + MAX_PROTECTED_APPS + " protected applications are allowed");
        }
        for (String appId : requested) {
            Apps app = appsService.get(appId, true);
            if (app == null || !Objects.equals(app.getInstId(), user.getInstId())) {
                throw new ValidationException("APP_PROTECTED_UNKNOWN",
                        "The application is not available in this institution: " + appId);
            }
        }
        String joined = String.join(",", requested);
        user.setProtectedApps(joined);
        if (!userInfoService.updateProtectedApps(user)) {
            throw new IllegalStateException(
                    "Failed to update protected applications for user " + user.getId());
        }
        currentUser.setProtectedApps(joined);
        return status(currentUser);
    }

    private void updateAppPassword(UserInfo user, String encoded) {
        if (!userInfoService.updateAppLoginPassword(user)) {
            throw new IllegalStateException(
                    "Failed to update the application password for user " + user.getId());
        }
        user.setAppLoginPassword(encoded);
    }

    private UserInfo reload(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "The signed-in account no longer exists");
        }
        return user;
    }

    private static UserInfo requireUser(UserInfo currentUser) {
        if (currentUser == null) {
            throw new NotFoundException("USER_NOT_FOUND", "The signed-in account was not found");
        }
        return currentUser;
    }

    private static List<String> splitProtectedApps(String protectedApps) {
        if (StringUtils.isBlank(protectedApps)) {
            return List.of();
        }
        return List.of(protectedApps.split(","));
    }
}