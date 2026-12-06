package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/app-password")
public class UcAppPasswordController {

    private final UcAppPasswordService service;

    public UcAppPasswordController(UcAppPasswordService service) {
        this.service = service;
    }

    @Operation(summary = "查询应用二次密码状态", operationId = "ucAppPasswordStatus")
    @GetMapping
    public UcAppPasswordViews.AppPasswordStatus status(@CurrentUser UserInfo currentUser) {
        return service.status(currentUser);
    }

    @Operation(summary = "设置应用二次密码", operationId = "ucAppPasswordSet")
    @PutMapping
    public UcAppPasswordViews.AppPasswordStatus set(@Valid @RequestBody UcAppPasswordViews.SetRequest request,
                                         @CurrentUser UserInfo currentUser) {
        return service.set(currentUser, request);
    }

    @Operation(summary = "清除应用二次密码", operationId = "ucAppPasswordClear")
    @DeleteMapping
    public UcAppPasswordViews.AppPasswordStatus clear(@CurrentUser UserInfo currentUser) {
        return service.clear(currentUser);
    }

    @Operation(summary = "维护受保护应用清单", operationId = "ucAppPasswordProtectedApps")
    @PutMapping("/protected-apps")
    public UcAppPasswordViews.AppPasswordStatus updateProtectedApps(
            @Valid @RequestBody UcAppPasswordViews.ProtectedAppsRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.updateProtectedApps(currentUser, request);
    }
}