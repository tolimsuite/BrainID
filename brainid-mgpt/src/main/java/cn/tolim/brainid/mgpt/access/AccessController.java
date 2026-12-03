package cn.tolim.brainid.mgpt.access;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/access/access")
public class AccessController {

    private final AccessApplicationService accessApplicationService;

    public AccessController(AccessApplicationService accessApplicationService) {
        this.accessApplicationService = accessApplicationService;
    }

    @GetMapping("/appsInGroup")
    public ApiEnvelope<cn.tolim.brainid.mgpt.support.PageResult<AccessViews.AccessView>>
    appsInGroup(AccessViews.AccessQuery query,
                @CurrentUser UserInfo currentUser) {
        return new ApiEnvelope<>(
                ApiEnvelope.FAIL,
                null,
                accessApplicationService.appsInGroup(query, currentUser));
    }

    @GetMapping("/appsNotInGroup")
    public ApiEnvelope<cn.tolim.brainid.mgpt.support.PageResult<AccessViews.AccessView>>
    appsNotInGroup(AccessViews.AccessQuery query,
                   @CurrentUser UserInfo currentUser) {
        return new ApiEnvelope<>(
                ApiEnvelope.FAIL,
                null,
                accessApplicationService.appsNotInGroup(query, currentUser));
    }

    @PostMapping("/add")
    public ApiEnvelope<Void> add(@RequestBody AccessViews.AccessRequest request,
                                 @CurrentUser UserInfo currentUser) {
        accessApplicationService.add(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        accessApplicationService.delete(ids, currentUser);
        return ApiEnvelope.success();
    }
}
