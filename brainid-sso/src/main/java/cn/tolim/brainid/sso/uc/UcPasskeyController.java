package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.provider.passkey.manager.PasskeyManager;
import cn.tolim.brainid.communal.authentication.provider.passkey.service.PasskeyService;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/passkeys")
@ConditionalOnProperty(prefix = "brainid.login.passkey", name = "enabled",
        havingValue = "true")
public class UcPasskeyController {

    private final PasskeyManager passkeyManager;
    private final PasskeyService passkeyService;

    public UcPasskeyController(PasskeyManager passkeyManager,
                               PasskeyService passkeyService) {
        this.passkeyManager = passkeyManager;
        this.passkeyService = passkeyService;
    }

    @Operation(summary = "Passkey列表", operationId = "ucPasskeyList")
    @GetMapping
    public List<UcViews.PasskeyView> list(@CurrentUser UserInfo currentUser) {
        return passkeyManager.getUserPasskeys(currentUser.getId()).stream()
                .map(UcPasskeyController::view)
                .toList();
    }

    @Operation(summary = "Passkey注册选项", operationId = "ucPasskeyRegistrationOptions")
    @PostMapping("/registration/options")
    public UcViews.PasskeyRegistrationOptions registrationOptions(
            @CurrentUser UserInfo currentUser) {
        Map<String, Object> options = passkeyManager.beginRegistration(
                currentUser.getId(),
                currentUser.getUsername(),
                displayName(currentUser));
        return toOptions(options);
    }

    @Operation(summary = "Passkey注册", operationId = "ucPasskeyRegister")
    @PostMapping("/registration")
    public UcViews.PasskeyView register(
            @Valid @RequestBody UcViews.PasskeyRegistrationFinish request,
            @CurrentUser UserInfo currentUser) {
        Map<String, Object> response = new HashMap<>();
        response.put("challengeId", request.challengeId());
        response.put("credentialId", request.credentialId());
        response.put("attestationObject", request.attestationObject());
        response.put("clientDataJSON", request.clientDataJSON());
        UserPasskey passkey = passkeyManager.finishRegistration(
                currentUser.getId(), response);
        if (passkey == null) {
            throw new ValidationException("PASSKEY_REGISTRATION_FAILED",
                    "The passkey could not be registered");
        }
        return view(passkey);
    }

    @Operation(summary = "重命名Passkey", operationId = "ucPasskeyRename")
    @PatchMapping("/{credentialId}")
    public UcViews.PasskeyView rename(@PathVariable String credentialId,
                                      @Valid @RequestBody UcViews.PasskeyRename request,
                                      @CurrentUser UserInfo currentUser) {
        UserPasskey passkey = passkeyService.getPasskeyByCredentialId(credentialId);
        if (passkey == null || !currentUser.getId().equals(passkey.getUserId())) {
            throw new NotFoundException("PASSKEY_NOT_FOUND",
                    "Passkey was not found: " + credentialId);
        }
        passkey.setDisplayName(request.displayName());
        if (!passkeyService.savePasskey(passkey)) {
            throw new IllegalStateException(
                    "Passkey could not be renamed: " + credentialId);
        }
        return view(passkey);
    }

    @Operation(summary = "删除Passkey", operationId = "ucPasskeyDelete")
    @DeleteMapping("/{credentialId}")
    public ResponseEntity<Void> delete(@PathVariable String credentialId,
                                       @CurrentUser UserInfo currentUser) {
        if (!passkeyManager.deleteUserPasskey(currentUser.getId(), credentialId)) {
            throw new NotFoundException("PASSKEY_NOT_FOUND",
                    "Passkey was not found: " + credentialId);
        }
        return ResponseEntity.noContent().build();
    }

    private static String displayName(UserInfo user) {
        return user.getDisplayName() == null || user.getDisplayName().isBlank()
                ? user.getUsername()
                : user.getDisplayName();
    }

    private static UcViews.PasskeyView view(UserPasskey passkey) {
        return new UcViews.PasskeyView(
                passkey.getId(),
                passkey.getCredentialId(),
                passkey.getDisplayName(),
                passkey.getDeviceType(),
                passkey.getSignatureCount() == null ? 0L : passkey.getSignatureCount(),
                passkey.getCreatedDate() == null
                        ? null : passkey.getCreatedDate().toInstant().toString(),
                passkey.getLastUsedDate() == null
                        ? null : passkey.getLastUsedDate().toInstant().toString());
    }

    @SuppressWarnings("unchecked")
    private static UcViews.PasskeyRegistrationOptions toOptions(
            Map<String, Object> options) {
        Map<String, Object> rp = (Map<String, Object>) options.get("rp");
        Map<String, Object> user = (Map<String, Object>) options.get("user");
        Map<String, Object> selection =
                (Map<String, Object>) options.get("authenticatorSelection");
        List<Map<String, Object>> parameters =
                (List<Map<String, Object>>) options.get("pubKeyCredParams");
        List<Map<String, Object>> excludeCredentials =
                (List<Map<String, Object>>) options.getOrDefault(
                        "excludeCredentials", List.of());
        return new UcViews.PasskeyRegistrationOptions(
                (String) options.get("challenge"),
                (String) options.get("challengeId"),
                ((Number) options.get("timeout")).longValue(),
                (String) options.get("attestation"),
                new UcViews.RelyingParty(
                        (String) rp.get("name"), (String) rp.get("id")),
                new UcViews.UserHandle(
                        (String) user.get("id"),
                        (String) user.get("name"),
                        (String) user.get("displayName")),
                parameters.stream()
                        .map(parameter -> new UcViews.CredentialParameter(
                                (String) parameter.get("type"),
                                ((Number) parameter.get("alg")).longValue()))
                        .toList(),
                new UcViews.AuthenticatorSelection(
                        (String) selection.get("authenticatorAttachment"),
                        (String) selection.get("userVerification"),
                        Boolean.TRUE.equals(selection.get("requireResidentKey"))),
                excludeCredentials.stream()
                        .map(credential -> new UcViews.CredentialDescriptor(
                                (String) credential.get("type"),
                                (String) credential.get("id")))
                        .toList());
    }
}