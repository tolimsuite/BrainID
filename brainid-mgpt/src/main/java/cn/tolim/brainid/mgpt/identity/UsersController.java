package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.http.MediaType;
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

import java.util.List;

@RestController
@RequestMapping("/users")
public class UsersController {

    private final UserApplicationService service;

    public UsersController(UserApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<UserView>> fetch(
            @ModelAttribute UserQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> query(@ModelAttribute UserQuery query,
                                   @CurrentUser UserInfo currentUser) {
        service.query(query, currentUser);
        return ApiEnvelope.success();
    }

    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<UserView> get(@PathVariable String id,
                                     @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @GetMapping(value = "/getByUsername/{username}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<UserView> getByUsername(@PathVariable String username,
                                               @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.getByUsername(username, currentUser));
    }

    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(@RequestBody UserView request,
                                 @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(@RequestBody UserView request,
                                    @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }

    @GetMapping(value = "/randomPassword", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<String> randomPassword() {
        return ApiEnvelope.success(service.randomPassword());
    }

    @PutMapping(value = "/changePassword", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> changePassword(
            @RequestBody UserChangePasswordRequest request,
            @CurrentUser UserInfo currentUser) {
        service.changePassword(request, currentUser);
        return ApiEnvelope.success();
    }

    @PostMapping(value = "/updateStatus", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> updateStatus(@ModelAttribute UserQuery request,
                                          @CurrentUser UserInfo currentUser) {
        service.updateStatus(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping("/updateAuthnType")
    public ApiEnvelope<Void> updateAuthenticationType(
            @RequestBody UserView request,
            @CurrentUser UserInfo currentUser) {
        service.updateAuthenticationType(request, currentUser);
        return ApiEnvelope.success();
    }

    @PostMapping("/import")
    public ApiEnvelope<Void> importUsers(@ModelAttribute UserImportForm form,
                                         @CurrentUser UserInfo currentUser) {
        service.importUsers(form, currentUser);
        return ApiEnvelope.success();
    }
}
