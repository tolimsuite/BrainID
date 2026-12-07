package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.machine.PersonalAccessToken;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/tokens")
public class UcTokenController {

    private final PersonalAccessTokenService tokenService;

    public UcTokenController(PersonalAccessTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Operation(summary = "个人访问令牌列表", operationId = "ucTokenList")
    @GetMapping
    public UcTokenViews.TokenPage list(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @RequestParam(name = "q", required = false) String q,
                                       @RequestParam(name = "status", required = false) String status,
                                       @CurrentUser UserInfo currentUser) {
        PersonalAccessTokenService.TokenPage tokens = tokenService.list(
                currentUser.getInstId(), currentUser.getId(), page, size, q, status);
        List<UcTokenViews.Token> items = tokens.items().stream()
                .map(UcTokenController::view)
                .toList();
        return new UcTokenViews.TokenPage(
                items, tokens.page(), tokens.size(), tokens.total());
    }

    @Operation(summary = "签发个人访问令牌", operationId = "ucTokenCreate")
    @PostMapping
    public ResponseEntity<UcTokenViews.IssuedToken> create(
            @Valid @RequestBody UcTokenViews.TokenCreate request,
            @CurrentUser UserInfo currentUser) {
        PersonalAccessTokenService.IssuedToken issued = tokenService.issue(
                currentUser.getInstId(), currentUser.getId(), request.name(),
                request.scopes(), request.expiresInDays());
        PersonalAccessToken token = issued.token();
        UcTokenViews.IssuedToken body = new UcTokenViews.IssuedToken(
                token.id(),
                token.name(),
                token.tokenPrefix(),
                PersonalAccessTokenService.scopesOf(token),
                token.expiresAt().toString(),
                token.status().name(),
                token.createdDate().toString(),
                issued.plaintext());
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create(ApiVersion.PREFIX + "/uc/tokens/" + token.id()))
                .body(body);
    }

    @Operation(summary = "撤销个人访问令牌", operationId = "ucTokenRevoke")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        tokenService.revoke(currentUser.getInstId(), currentUser.getId(), id);
        return ResponseEntity.noContent().build();
    }

    private static UcTokenViews.Token view(PersonalAccessToken token) {
        return new UcTokenViews.Token(
                token.id(),
                token.name(),
                token.tokenPrefix(),
                PersonalAccessTokenService.scopesOf(token),
                token.expiresAt().toString(),
                token.lastUsed() == null ? null : token.lastUsed().toString(),
                token.status().name(),
                token.createdDate().toString());
    }
}