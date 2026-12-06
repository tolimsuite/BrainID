package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.web.security.CsrfTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/csrf")
@ConditionalOnProperty(prefix = "brainid.web.csrf", name = "enabled", havingValue = "true")
public class UcCsrfController {

    private final CsrfTokenService csrfTokenService;

    public UcCsrfController(CsrfTokenService csrfTokenService) {
        this.csrfTokenService = csrfTokenService;
    }

    @Operation(summary = "读取CSRF令牌", operationId = "ucCsrfTokenGet")
    @GetMapping
    public UcCsrfViews.Token token(HttpServletRequest request, HttpServletResponse response) {
        return new UcCsrfViews.Token(
                csrfTokenService.currentToken(request, response),
                csrfTokenService.headerName());
    }
}