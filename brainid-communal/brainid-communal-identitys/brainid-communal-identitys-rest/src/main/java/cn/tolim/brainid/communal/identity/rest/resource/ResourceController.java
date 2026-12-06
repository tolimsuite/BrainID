package cn.tolim.brainid.communal.identity.rest.resource;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.entity.AppResourcesVo;
import cn.tolim.brainid.communal.data.authz.service.AuthzResourceService;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.Set;

@RestController("identityResourceController")
@RequestMapping("/open/idm/Resources")
public class ResourceController {
    static final Logger logger = LoggerFactory.getLogger(ResourceController.class);

    @Autowired
    UserInfoService userInfoService;

    @Autowired
    AppsService appsService;

    @Autowired
    AuthzResourceService authzResourceService;

    @Operation(summary = "获取应用功能权限清单", description = "获取应用功能权限清单", method = "GET")
    @GetMapping("/functionList")
    public Message<AppResourcesVo> getFunctionList(@RequestParam String userId) {
        logger.debug("userId {} ", userId);
        UserInfo user = userInfoService.get(userId);
        // Resolve the current application before building the resource view.
        User principal = (User) AuthorizationUtils.getAuthentication().getPrincipal();
        Apps app = appsService.get(principal.getUsername(), true);
        logger.debug("appId {} ", app.getId());
        Apps relatedApp = new Apps();
        if (user != null) {
            relatedApp.setId(app.getId());
            relatedApp.setAppName(app.getAppName());
            relatedApp.setLoginUrl(app.getLoginUrl());
            relatedApp.setLogoutUrl(app.getLogoutUrl());
            relatedApp.setProtocol(app.getProtocol());
            relatedApp.setCategory(app.getCategory());
            relatedApp.setVendor(app.getVendor());
            relatedApp.setVendorUrl(app.getVendorUrl());
            relatedApp.setDescription(app.getDescription());
            Set<Resources> functions = authzResourceService.getResourcesBySubject(user, app);
            return new Message<>(new AppResourcesVo(relatedApp, functions));
        } else {
            return new Message<>(new AppResourcesVo(relatedApp, new HashSet<>()));
        }
    }
}
