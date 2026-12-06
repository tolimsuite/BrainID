package cn.tolim.brainid.sso.devicetrust;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;

@Tag(name = "设备信任")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/device")
public class DeviceTrustController {

    private final DeviceTrustService service;
    private final DeviceTrustProperties properties;

    public DeviceTrustController(DeviceTrustService service, DeviceTrustProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    @Operation(summary = "注册受信设备", operationId = "deviceTrustRegister")
    @PostMapping("/register")
    public ResponseEntity<DeviceTrustViews.Device> register(
            @Valid @RequestBody DeviceTrustViews.RegisterRequest request,
            @CurrentUser UserInfo currentUser,
            HttpServletResponse response) {
        DeviceTrustViews.Device device = service.register(currentUser, request);
        ResponseCookie cookie = ResponseCookie.from(properties.cookieName(), device.deviceId())
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite(properties.cookieSameSite())
                .path("/")
                .maxAge(Duration.ofSeconds(properties.cookieMaxAgeSeconds()))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.created(
                        URI.create(ApiVersion.PREFIX + "/uc/devices/" + device.id()))
                .body(device);
    }

    @Operation(summary = "上报设备姿态", operationId = "deviceTrustReport")
    @PostMapping("/report")
    public DeviceTrustViews.Device report(
            @Valid @RequestBody DeviceTrustViews.ReportRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.report(currentUser, request);
    }
}