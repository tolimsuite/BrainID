package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/access/groupmembers")
public class GroupMembersController {

    private final GroupMemberApplicationService service;

    public GroupMembersController(GroupMemberApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<GroupMemberView>> fetch(
            @ModelAttribute GroupMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @GetMapping(value = "/memberIn")
    public ApiEnvelope<PageResult<GroupMemberView>> membersIn(
            @ModelAttribute GroupMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.membersIn(query, currentUser));
    }

    @GetMapping(value = "/memberNotIn")
    public ApiEnvelope<PageResult<GroupMemberView>> membersNotIn(
            @ModelAttribute GroupMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.membersNotIn(query, currentUser));
    }

    @GetMapping(value = "/noMember")
    public ApiEnvelope<PageResult<GroupView>> groupsWithoutMember(
            @ModelAttribute GroupMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.groupsWithoutMember(query, currentUser));
    }

    @PostMapping(value = "/add")
    public ApiEnvelope<Void> add(@RequestBody GroupMemberView request,
                                 @CurrentUser UserInfo currentUser) {
        service.addMembers(request, currentUser);
        return ApiEnvelope.success();
    }

    @PostMapping(value = "/addMember2Groups")
    public ApiEnvelope<Void> addMemberToGroups(@RequestBody GroupMemberView request,
                                               @CurrentUser UserInfo currentUser) {
        service.addMemberToGroups(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }
}
