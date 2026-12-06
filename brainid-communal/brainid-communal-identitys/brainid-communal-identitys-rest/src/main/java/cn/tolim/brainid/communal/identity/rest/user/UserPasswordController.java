package cn.tolim.brainid.communal.identity.rest.user;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.User;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.IOException;

@Controller("identityUserPasswordController")
@RequestMapping(value = {"/open/idm/Users"})
public class UserPasswordController {

    static final Logger _logger = LoggerFactory.getLogger(UserPasswordController.class);

    @Autowired
    UserInfoService userInfoService;

    @Autowired
    AppsService appsService;

    @Operation(summary = "修改用户密码")
    @PostMapping(value = "/changePassword")
    @ResponseBody
    public Message<Boolean> changePassword(@RequestParam(required = true) String username,
                                           @RequestParam(required = true) String password) throws IOException {
        _logger.debug("Password change requested for username {} ", username);
        // Resolve the application from the authenticated principal before looking up the user.
        User principal = (User) AuthorizationUtils.getAuthentication().getPrincipal();
        String appId = principal.getUsername();
        Apps app = appsService.get(appId);
        UserInfo loadUserInfo = userInfoService.findByUsernameAndInstId(username, app.getInstId());
        if (loadUserInfo != null) {
            ChangePassword changePassword = new ChangePassword(loadUserInfo);
            changePassword.setPassword(password);
            changePassword.setDecipherable(loadUserInfo.getDecipherable());
            userInfoService.changePassword(changePassword, true);
            return new Message<>(Message.SUCCESS, "Change password success", true);
        }
        return new Message<>(Message.FAIL, "Change password fail", false);
    }

}
