package cn.tolim.brainid.portal.endpoint.login;

import static cn.tolim.brainid.communal.constant.AuthnConstants.LOGIN_CONFIG;

import cn.tolim.brainid.portal.pojo.result.LoginConfigResult;
import cn.tolim.brainid.portal.service.LoginConfigService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Login configuration")
@Slf4j
@RestController
@RequestMapping(value = LOGIN_CONFIG, method = RequestMethod.GET)
public class LoginConfigController {

  @GetMapping
  public ApiRestResult<LoginConfigResult> getLoginConfig() {
    return ApiRestResult.ok(loginConfigService.getLoginConfig());
  }

  private final LoginConfigService loginConfigService;

  public LoginConfigController(LoginConfigService loginConfigService) {
    this.loginConfigService = loginConfigService;
  }
}
