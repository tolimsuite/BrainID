package cn.tolim.brainid.sso.web;

import java.security.Principal;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageService;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageView;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/oauth2/consent")
public final class ConsentContextController {

    private final ConsentPageService consentPage;
    private final LocalAccountDirectory accounts;

    public ConsentContextController(ConsentPageService consentPage, LocalAccountDirectory accounts) {
        this.consentPage = consentPage;
        this.accounts = accounts;
    }

    @GetMapping("/context")
    public ResponseEntity<ConsentContextResponse> context(
            @RequestParam("client_id") String clientId,
            @RequestParam(name = "scope", required = false) String scope,
            Principal principal) {
        if (clientId == null || clientId.isBlank()) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, "client_id must not be blank");
        }
        ConsentPageView view = consentPage.load(clientId, scope, principal.getName());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ConsentContextResponse.from(view, displayName(principal.getName())));
    }

    private String displayName(String loginId) {
        try {
            return accounts.findAccount(Long.parseLong(loginId))
                    .map(account -> account.displayName() == null || account.displayName().isBlank()
                            ? account.loginName()
                            : account.displayName())
                    .orElse(loginId);
        } catch (NumberFormatException nonNumericLoginId) {
            return loginId;
        }
    }
}