package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequest;
import cn.tolim.brainid.communal.data.idm.privacy.UserPrivacyExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/privacy")
public class UcPrivacyController {

    private final UcPrivacyService service;

    public UcPrivacyController(UcPrivacyService service) {
        this.service = service;
    }

    @Operation(summary = "导出当前用户个人数据")
    @GetMapping("/export")
    public UserPrivacyExport export(@CurrentUser UserInfo currentUser) {
        return service.export(currentUser);
    }

    @Operation(summary = "提交隐私数据主体请求")
    @PostMapping("/requests")
    public ResponseEntity<UcPrivacyViews.RequestView> create(
            @Valid @RequestBody UcPrivacyViews.CreateRequest request,
            @CurrentUser UserInfo currentUser) {
        GdprRequest created = service.create(request.type(), request.confirm(), currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(UcPrivacyService.view(created));
    }

    @Operation(summary = "分页查询隐私数据主体请求")
    @GetMapping("/requests")
    public UcPrivacyViews.RequestPage requests(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "status", required = false) String status,
            @CurrentUser UserInfo currentUser) {
        return service.requests(page, size, type, status, currentUser);
    }

    @Operation(summary = "查询隐私数据主体请求详情")
    @GetMapping("/requests/{id}")
    public UcPrivacyViews.RequestView request(@PathVariable String id,
                                              @CurrentUser UserInfo currentUser) {
        return service.get(id, currentUser);
    }
}