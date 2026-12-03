package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/config/ldapcontext")
public class LdapContextController {

    private final ConfigurationApplicationService service;

    public LdapContextController(ConfigurationApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/get", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ConfigurationViews.LdapContext> get(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.ldapContext(currentUser).orElse(null));
    }

    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody ConfigurationViews.LdapContext request,
            @CurrentUser UserInfo currentUser) {
        service.updateLdapContext(request, currentUser);
        return ApiEnvelope.success();
    }

    @PostMapping(value = "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> test(@CurrentUser UserInfo currentUser) {
        return service.testLdapContext(currentUser)
                ? ApiEnvelope.success() : ApiEnvelope.failure("LDAP connection failed");
    }
}
