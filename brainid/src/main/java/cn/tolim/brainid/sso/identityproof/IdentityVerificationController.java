package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "UC个人中心")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/identity/verification")
public class IdentityVerificationController {

    private final IdentityVerificationService identityVerificationService;

    public IdentityVerificationController(
            IdentityVerificationService identityVerificationService) {
        this.identityVerificationService = identityVerificationService;
    }

    @Operation(summary = "发起证件核验", operationId = "ucIdentityVerificationStart")
    @PostMapping("/start")
    public ResponseEntity<IdentityProofViews.IdentityVerificationView> start(
            @CurrentUser UserInfo currentUser) {
        IdentityProofViews.IdentityVerificationView view =
                identityVerificationService.start(currentUser);
        return ResponseEntity.created(statusLocation(view)).body(view);
    }

    @Operation(summary = "完成证件核验", operationId = "ucIdentityVerificationComplete")
    @PostMapping("/complete")
    public IdentityProofViews.IdentityVerificationView complete(
            @Valid @RequestBody IdentityProofViews.IdvCompleteRequest request,
            @CurrentUser UserInfo currentUser) {
        return identityVerificationService.complete(currentUser, request);
    }

    @Operation(summary = "查询证件核验状态", operationId = "ucIdentityVerificationStatus")
    @GetMapping("/status")
    public IdentityProofViews.IdentityVerificationView status(
            @RequestParam(name = "reference", required = false) String reference,
            @CurrentUser UserInfo currentUser) {
        return identityVerificationService.status(currentUser, reference);
    }

    private static URI statusLocation(IdentityProofViews.IdentityVerificationView view) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(ApiVersion.PREFIX + "/uc/identity/verification/status")
                .queryParam("reference", view.reference())
                .build()
                .toUri();
    }
}