package cn.tolim.brainid.mgpt.identityprovider;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "人脸与证件核验 Provider")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/identity-providers")
public class IdentityProviderConfigController {

    private final IdentityProviderConfigApplicationService service;

    public IdentityProviderConfigController(IdentityProviderConfigApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询人脸与证件核验 Provider 配置")
    @GetMapping
    public IdentityProviderViews.ConfigPage page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.page(page, size, currentUser);
    }

    @Operation(summary = "新增或更新人脸或证件核验 Provider 配置")
    @PutMapping("/{type}")
    public IdentityProviderViews.ConfigView save(
            @PathVariable String type,
            @Valid @RequestBody IdentityProviderViews.ConfigRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.save(type, request, currentUser);
    }
}