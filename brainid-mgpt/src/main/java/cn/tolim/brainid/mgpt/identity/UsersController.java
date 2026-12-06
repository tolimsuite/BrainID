package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.tag.UserTagApplicationService;
import cn.tolim.brainid.mgpt.tag.UserTagViews;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/users")
public class UsersController {

    private static final MediaType TEXT_CSV_UTF8 =
            new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final UserApplicationService service;
    private final UserExportApplicationService exportService;
    private final UserMergeApplicationService mergeService;
    private final UserImpersonationApplicationService impersonationService;
    private final UserTagApplicationService userTagService;

    public UsersController(UserApplicationService service,
                           UserExportApplicationService exportService,
                           UserMergeApplicationService mergeService,
                           UserImpersonationApplicationService impersonationService,
                           UserTagApplicationService userTagService) {
        this.service = service;
        this.exportService = exportService;
        this.mergeService = mergeService;
        this.impersonationService = impersonationService;
        this.userTagService = userTagService;
    }

    @Operation(summary = "分页查询用户")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<UserView>> fetch(
            @ModelAttribute UserQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @Operation(summary = "检查用户是否存在")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> query(@ModelAttribute UserQuery query,
                                   @CurrentUser UserInfo currentUser) {
        service.query(query, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "获取用户详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<UserView> get(@PathVariable String id,
                                     @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @Operation(summary = "按用户名获取用户详情")
    @GetMapping(value = "/getByUsername/{username}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<UserView> getByUsername(@PathVariable String username,
                                               @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.getByUsername(username, currentUser));
    }

    @Operation(summary = "新增用户")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(@RequestBody UserView request,
                                 @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新用户")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(@RequestBody UserView request,
                                    @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除用户")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "生成随机密码")
    @GetMapping(value = "/randomPassword", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<String> randomPassword() {
        return ApiEnvelope.success(service.randomPassword());
    }

    @Operation(summary = "修改用户密码")
    @PutMapping(value = "/changePassword", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> changePassword(
            @RequestBody UserChangePasswordRequest request,
            @CurrentUser UserInfo currentUser) {
        service.changePassword(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新用户状态")
    @PostMapping(value = "/updateStatus", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> updateStatus(@ModelAttribute UserQuery request,
                                          @CurrentUser UserInfo currentUser) {
        service.updateStatus(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新用户认证方式")
    @PutMapping("/updateAuthnType")
    public ApiEnvelope<Void> updateAuthenticationType(
            @RequestBody UserView request,
            @CurrentUser UserInfo currentUser) {
        service.updateAuthenticationType(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "导入用户")
    @PostMapping("/import")
    public ApiEnvelope<Void> importUsers(@ModelAttribute UserImportForm form,
                                         @CurrentUser UserInfo currentUser) {
        service.importUsers(form, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "导出用户")
    @GetMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<StreamingResponseBody> export(
            @ModelAttribute UserExportQuery query,
            @CurrentUser UserInfo currentUser) {
        StreamingResponseBody body =
                outputStream -> exportService.export(query, currentUser, outputStream);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users.csv\"")
                .contentType(TEXT_CSV_UTF8)
                .body(body);
    }

    @Operation(summary = "合并用户")
    @PostMapping(value = "/{id}/merge", produces = MediaType.APPLICATION_JSON_VALUE)
    public UserMergeView merge(@PathVariable String id,
                               @Valid @RequestBody UserMergeRequest request,
                               @CurrentUser UserInfo currentUser) {
        return mergeService.merge(id, request, currentUser);
    }

    @Operation(summary = "为用户创建模拟登录票据")
    @PostMapping(value = "/{id}/impersonate", produces = MediaType.APPLICATION_JSON_VALUE)
    public ImpersonationTicketView impersonate(
            @PathVariable String id,
            @Valid @RequestBody ImpersonationRequest request,
            @CurrentUser UserInfo currentUser) {
        return impersonationService.impersonate(id, request, currentUser);
    }

    @Operation(summary = "分页查询用户标签")
    @GetMapping(value = "/{id}/tags", produces = MediaType.APPLICATION_JSON_VALUE)
    public PageResult<UserTagViews.UserTagView> tags(
            @PathVariable String id,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return userTagService.tagsOfUser(id, page, size, currentUser);
    }

    @Operation(summary = "为用户分配标签")
    @PostMapping(value = "/{id}/tags", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserTagViews.UserTagView> assignTag(
            @PathVariable String id,
            @Valid @RequestBody UserTagViews.UserTagAssignmentRequest request,
            @CurrentUser UserInfo currentUser) {
        UserTagViews.UserTagView tag = userTagService.assign(id, request.tagId(), currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{tagId}")
                .buildAndExpand(tag.id())
                .toUri()).body(tag);
    }

    @Operation(summary = "移除用户标签")
    @DeleteMapping("/{id}/tags/{tagId}")
    public ResponseEntity<Void> unassignTag(@PathVariable String id,
                                            @PathVariable String tagId,
                                            @CurrentUser UserInfo currentUser) {
        userTagService.unassign(id, tagId, currentUser);
        return ResponseEntity.noContent().build();
    }
}