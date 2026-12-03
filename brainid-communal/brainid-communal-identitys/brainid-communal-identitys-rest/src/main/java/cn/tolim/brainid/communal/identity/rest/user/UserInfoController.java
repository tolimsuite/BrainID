package cn.tolim.brainid.communal.identity.rest.user;

import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController("identityUserInfoController")
@RequestMapping(value = {"/api/idm/Users"})
public class UserInfoController {

    static final Logger _logger = LoggerFactory.getLogger(UserInfoController.class);

    @Autowired
    UserInfoService userInfoService;

    @GetMapping(value = "/{id}")
    public UserInfo getUser(
            @PathVariable String id) {
        _logger.debug("UserInfo id {}", id);
        UserInfo loadUserInfo = userInfoService.get(id);
        loadUserInfo.setDecipherable(null);
        return loadUserInfo;
    }

    @PostMapping
    public UserInfo create(@RequestBody UserInfo userInfo) {
        _logger.debug("UserInfo content {} ", userInfo);
        UserInfo loadUserInfo = userInfoService.findByUsername(userInfo.getUsername());
        if (loadUserInfo != null) {
            userInfoService.update(userInfo);
        } else {
            userInfoService.insert(userInfo);
        }
        return userInfo;
    }

    @PutMapping(value = "/{id}")
    public UserInfo replace(@PathVariable String id,
                            @RequestBody UserInfo userInfo) {
        _logger.debug("UserInfo content {} ", userInfo);
        UserInfo loadUserInfo = userInfoService.findByUsername(userInfo.getUsername());
        if (loadUserInfo != null) {
            userInfoService.update(userInfo);
        } else {
            userInfoService.insert(userInfo);
        }
        return userInfo;
    }

    @DeleteMapping(value = "/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void delete(@PathVariable final String id) {
        _logger.debug("UserInfo id {} ", id);
        userInfoService.delete(id);
    }

    @GetMapping(value = {"/.search"}, produces = {MediaType.APPLICATION_JSON_VALUE})
    public Message<JpaPageResults<UserInfo>> search(@ModelAttribute UserInfo userInfo) {
        _logger.debug("UserInfo {}", userInfo);
        if (StringUtils.isBlank(userInfo.getInstId())) {
            userInfo.setInstId("1");
        }
        return new Message<>(userInfoService.fetchPageResults(userInfo));
    }

}
