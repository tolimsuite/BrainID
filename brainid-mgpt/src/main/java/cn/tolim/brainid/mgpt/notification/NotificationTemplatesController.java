package cn.tolim.brainid.mgpt.notification;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/notification-templates")
public class NotificationTemplatesController {

    private final NotificationApplicationService notificationApplicationService;

    public NotificationTemplatesController(
            NotificationApplicationService notificationApplicationService) {
        this.notificationApplicationService = notificationApplicationService;
    }

    @Operation(summary = "分页查询通知模板")
    @GetMapping
    public PageResult<NotificationViews.Template> list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "code", required = false) String code,
            @CurrentUser UserInfo currentUser) {
        return notificationApplicationService.templates(page, size, code, currentUser);
    }

    @Operation(summary = "创建通知模板")
    @PostMapping
    public ResponseEntity<NotificationViews.Template> create(
            @Valid @RequestBody NotificationViews.TemplateRequest request,
            @CurrentUser UserInfo currentUser) {
        NotificationViews.Template created =
                notificationApplicationService.createTemplate(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新通知模板")
    @PutMapping("/{id}")
    public NotificationViews.Template update(
            @PathVariable("id") String id,
            @Valid @RequestBody NotificationViews.TemplateRequest request,
            @CurrentUser UserInfo currentUser) {
        return notificationApplicationService.updateTemplate(id, request, currentUser);
    }

    @Operation(summary = "删除通知模板")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        notificationApplicationService.deleteTemplate(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "测试发送通知模板")
    @PostMapping("/{id}/test")
    public NotificationViews.DeliveryLog test(
            @PathVariable("id") String id,
            @Valid @RequestBody NotificationViews.TemplateTestRequest request,
            @CurrentUser UserInfo currentUser) {
        return notificationApplicationService.testTemplate(id, request, currentUser);
    }
}