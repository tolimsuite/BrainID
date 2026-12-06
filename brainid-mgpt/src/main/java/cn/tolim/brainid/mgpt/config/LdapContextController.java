package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/ldapcontext")
public class LdapContextController {

    private final ConfigurationApplicationService service;

    public LdapContextController(ConfigurationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "获取 LDAP 配置")
    @GetMapping(value = "/get", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ConfigurationViews.LdapContext> get(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.ldapContext(currentUser).orElse(null));
    }

    @Operation(summary = "更新 LDAP 配置")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody ConfigurationViews.LdapContext request,
            @CurrentUser UserInfo currentUser) {
        service.updateLdapContext(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "测试 LDAP 连接")
    @PostMapping(value = "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> test(@CurrentUser UserInfo currentUser) {
        return service.testLdapContext(currentUser)
                ? ApiEnvelope.success() : ApiEnvelope.failure("LDAP connection failed");
    }
}