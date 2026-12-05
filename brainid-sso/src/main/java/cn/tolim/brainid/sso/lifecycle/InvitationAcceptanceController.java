package cn.tolim.brainid.sso.lifecycle;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "账号生命周期")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/invitations")
public class InvitationAcceptanceController {

    private final InvitationAcceptanceService service;

    public InvitationAcceptanceController(InvitationAcceptanceService service) {
        this.service = service;
    }

    @Operation(summary = "校验邀请链接", operationId = "signInvitationValidate")
    @GetMapping("/validate")
    public LifecycleViews.InvitationValidation validate(@RequestParam String token,
                                                       HttpServletRequest request) {
        return service.validate(token, WebContext.getRequestIpAddress(request));
    }

    @Operation(summary = "接受邀请并创建账号", operationId = "signInvitationAccept")
    @PostMapping("/accept")
    public LifecycleViews.AcceptedAccount accept(
            @Valid @RequestBody LifecycleViews.InvitationAcceptance request,
            HttpServletRequest httpRequest) {
        return service.accept(request, WebContext.getRequestIpAddress(httpRequest));
    }
}