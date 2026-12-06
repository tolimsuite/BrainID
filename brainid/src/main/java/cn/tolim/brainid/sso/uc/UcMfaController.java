package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/mfa")
public class UcMfaController {

    private static final String PENDING_SECRET_ATTRIBUTE = "brainid.uc.mfa.pending-secret";
    private static final String PENDING_HOTP_SECRET_ATTRIBUTE =
            "brainid.uc.mfa.pending-hotp-secret";
    private static final String RECOVERY_CODES_PATH = ApiVersion.PREFIX + "/uc/mfa/recovery-codes";

    private final UcMfaService ucMfaService;

    public UcMfaController(UcMfaService ucMfaService) {
        this.ucMfaService = ucMfaService;
    }

    @Operation(summary = "双因素认证状态", operationId = "ucMfaStatus")
    @GetMapping
    public UcViews.MfaStatus status(@CurrentUser UserInfo currentUser) {
        return ucMfaService.status(currentUser);
    }

    @Operation(summary = "生成TOTP密钥", operationId = "ucMfaTotpGenerate")
    @PostMapping("/totp/generate")
    public UcViews.MfaSetup generate(HttpServletRequest request,
                                     @CurrentUser UserInfo currentUser) {
        UcViews.MfaSetup setup = ucMfaService.generateTotp(currentUser);
        request.getSession(true).setAttribute(PENDING_SECRET_ATTRIBUTE, setup.secret());
        return setup;
    }

    @Operation(summary = "绑定TOTP", operationId = "ucMfaTotpBind")
    @PostMapping("/totp/bind")
    public void bind(@Valid @RequestBody UcViews.MfaBind body,
                     HttpServletRequest request,
                     @CurrentUser UserInfo currentUser) {
        Object pending = request.getSession(true).getAttribute(PENDING_SECRET_ATTRIBUTE);
        ucMfaService.bindTotp(currentUser, pending instanceof String value ? value : "", body);
        request.getSession(true).removeAttribute(PENDING_SECRET_ATTRIBUTE);
    }

    @Operation(summary = "解绑TOTP", operationId = "ucMfaTotpUnbind")
    @DeleteMapping("/totp")
    public ResponseEntity<Void> unbind(@Valid @RequestBody UcViews.MfaReauth body,
                                       @CurrentUser UserInfo currentUser) {
        ucMfaService.unbindTotp(currentUser, body.password());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "生成HOTP密钥", operationId = "ucMfaHotpGenerate")
    @PostMapping("/hotp/generate")
    public UcViews.MfaHotpSetup generateHotp(HttpServletRequest request,
                                             @CurrentUser UserInfo currentUser) {
        UcViews.MfaHotpSetup setup = ucMfaService.generateHotp(currentUser);
        request.getSession(true).setAttribute(PENDING_HOTP_SECRET_ATTRIBUTE, setup.secret());
        return setup;
    }

    @Operation(summary = "绑定HOTP", operationId = "ucMfaHotpBind")
    @PostMapping("/hotp/bind")
    public void bindHotp(@Valid @RequestBody UcViews.MfaBind body,
                         HttpServletRequest request,
                         @CurrentUser UserInfo currentUser) {
        Object pending = request.getSession(true).getAttribute(PENDING_HOTP_SECRET_ATTRIBUTE);
        ucMfaService.bindHotp(currentUser, pending instanceof String value ? value : "", body);
        request.getSession(true).removeAttribute(PENDING_HOTP_SECRET_ATTRIBUTE);
    }

    @Operation(summary = "解绑HOTP", operationId = "ucMfaHotpUnbind")
    @DeleteMapping("/hotp")
    public ResponseEntity<Void> unbindHotp(@Valid @RequestBody UcViews.MfaReauth body,
                                          @CurrentUser UserInfo currentUser) {
        ucMfaService.unbindHotp(currentUser, body.password());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "恢复代码状态", operationId = "ucMfaRecoveryStatus")
    @GetMapping("/recovery-codes")
    public UcViews.RecoveryStatus recoveryStatus(@CurrentUser UserInfo currentUser) {
        return ucMfaService.recoveryStatus(currentUser);
    }

    @Operation(summary = "生成恢复代码", operationId = "ucMfaRecoveryGenerate")
    @PostMapping("/recovery-codes")
    public ResponseEntity<UcViews.RecoveryCodes> generateRecoveryCodes(
            @CurrentUser UserInfo currentUser) {
        UcViews.RecoveryCodes codes = ucMfaService.generateRecoveryCodes(currentUser);
        return ResponseEntity.created(URI.create(RECOVERY_CODES_PATH)).body(codes);
    }

    @Operation(summary = "撤销恢复代码", operationId = "ucMfaRecoveryRevoke")
    @DeleteMapping("/recovery-codes")
    public ResponseEntity<Void> revokeRecoveryCodes(@CurrentUser UserInfo currentUser) {
        ucMfaService.revokeRecoveryCodes(currentUser);
        return ResponseEntity.noContent().build();
    }
}