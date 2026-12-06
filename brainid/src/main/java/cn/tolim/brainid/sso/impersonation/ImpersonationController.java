package cn.tolim.brainid.sso.impersonation;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/impersonation")
public class ImpersonationController {

    private final ImpersonationService service;

    public ImpersonationController(ImpersonationService service) {
        this.service = service;
    }

    @Operation(summary = "消费用户模拟票据换取访问令牌")
    @PostMapping("/consume")
    public ImpersonationViews.Consumption consume(
            @Valid @RequestBody ImpersonationViews.ConsumeRequest request) {
        return service.consume(request.ticket());
    }
}