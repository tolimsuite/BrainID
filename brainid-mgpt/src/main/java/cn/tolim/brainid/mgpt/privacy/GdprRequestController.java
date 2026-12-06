package cn.tolim.brainid.mgpt.privacy;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/gdpr-requests")
public class GdprRequestController {

    private final GdprRequestApplicationService service;

    public GdprRequestController(GdprRequestApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 GDPR 请求")
    @GetMapping
    public PageResult<PrivacyViews.GdprRequestView> fetch(
            @ModelAttribute PrivacyViews.GdprRequestQuery query,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(query, currentUser);
    }

    @Operation(summary = "查询 GDPR 请求详情")
    @GetMapping("/{id}")
    public PrivacyViews.GdprRequestDetail get(@PathVariable String id,
                                              @CurrentUser UserInfo currentUser) {
        return service.get(id, currentUser);
    }

    @Operation(summary = "执行 GDPR 导出或删除请求")
    @PostMapping("/{id}/execute")
    public PrivacyViews.GdprRequestDetail execute(@PathVariable String id,
                                                  @CurrentUser UserInfo currentUser) {
        return service.execute(id, currentUser);
    }
}