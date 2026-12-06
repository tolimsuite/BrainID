package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/branding")
public class SignBrandingController {

    private final SignBrandingService brandingService;

    public SignBrandingController(SignBrandingService brandingService) {
        this.brandingService = brandingService;
    }

    @Operation(summary = "查询应用登录页品牌配置")
    @GetMapping("/{appId}")
    public SignViews.Envelope<SignBrandingViews.Branding> branding(@PathVariable String appId) {
        return SignViews.Envelope.success(brandingService.loginBranding(appId));
    }
}