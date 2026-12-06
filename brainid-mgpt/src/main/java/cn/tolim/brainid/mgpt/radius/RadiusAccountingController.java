package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "RADIUS 计费")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/radius/accounting")
public class RadiusAccountingController {

    private final RadiusAccountingApplicationService service;

    public RadiusAccountingController(RadiusAccountingApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 RADIUS 计费记录")
    @GetMapping
    public RadiusAccountingViews.AccountingPage page(
            @RequestParam(required = false) String sessionId,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String nasIp,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.page(page, size, sessionId, username, nasIp, status, from, to, currentUser);
    }
}