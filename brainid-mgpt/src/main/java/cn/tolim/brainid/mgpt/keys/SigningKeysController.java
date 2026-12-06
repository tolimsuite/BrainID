package cn.tolim.brainid.mgpt.keys;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/signing-keys")
public class SigningKeysController {

    private final SigningKeysApplicationService service;

    public SigningKeysController(SigningKeysApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询签名密钥")
    @GetMapping
    public PageResult<SigningKeyViews.SigningKeyView> page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.page(page, size, currentUser);
    }

    @Operation(summary = "生成签名密钥")
    @PostMapping
    public ResponseEntity<SigningKeyViews.SigningKeyView> generate(
            @Valid @RequestBody SigningKeyViews.GenerateRequest request,
            @CurrentUser UserInfo currentUser) {
        SigningKeyViews.SigningKeyView created = service.generate(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "启用签名密钥")
    @PostMapping("/{id}/activate")
    public SigningKeyViews.SigningKeyView activate(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.activate(id, currentUser);
    }

    @Operation(summary = "停用签名密钥")
    @PostMapping("/{id}/retire")
    public SigningKeyViews.SigningKeyView retire(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.retire(id, currentUser);
    }

    @Operation(summary = "轮换签名密钥")
    @PostMapping("/rotate")
    public ResponseEntity<SigningKeyViews.SigningKeyView> rotate(
            @Valid @RequestBody SigningKeyViews.RotateRequest request,
            @CurrentUser UserInfo currentUser) {
        SigningKeyViews.SigningKeyView rotated = service.rotate(request, currentUser);
        URI location = URI.create(ApiVersion.PREFIX + "/signing-keys/" + rotated.id());
        return ResponseEntity.created(location).body(rotated);
    }

    @Operation(summary = "删除签名密钥")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "获取指定用途的 JWKS 公钥集")
    @GetMapping("/jwks")
    public SigningKeyViews.Jwks jwks(
            @RequestParam String purpose,
            @CurrentUser UserInfo currentUser) {
        return service.jwks(purpose, currentUser);
    }
}