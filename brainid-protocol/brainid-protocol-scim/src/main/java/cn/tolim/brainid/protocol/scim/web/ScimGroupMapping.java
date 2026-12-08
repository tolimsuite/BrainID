package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupMember;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.error.ScimException;

public final class ScimGroupMapping {

    public static final String GROUP_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:Group";

    public static ScimGroupDraft draft(ScimGroupCreateRequest request) {
        return new ScimGroupDraft(request.displayName(), memberIds(request.members()));
    }

    public static ScimGroupDraft draft(ScimGroupReplaceRequest request) {
        return new ScimGroupDraft(request.displayName(), memberIds(request.members()));
    }

    public static ScimGroupResponse response(ScimGroup group) {
        List<ScimMemberResponse> members = group.members().stream()
                .map(ScimGroupMapping::memberResponse)
                .toList();
        return new ScimGroupResponse(
                List.of(GROUP_SCHEMA),
                Long.toString(group.orgUnitId()),
                group.displayName(),
                members,
                new ScimMeta(
                        group.createdAt(),
                        group.updatedAt(),
                        location(group.orgUnitId()),
                        "Group",
                        ScimETags.version(group.version())));
    }

    public static ScimListResponse<ScimGroupResponse> listResponse(
            ScimPageResult<ScimGroup> result, ScimPage page) {
        List<ScimGroupResponse> responses = result.items().stream()
                .map(ScimGroupMapping::response)
                .toList();
        return ScimListResponse.of(responses, result.totalResults(), page.startIndex());
    }

    public static String location(long groupId) {
        return ApiVersion.path("scim/v2/Groups/" + groupId);
    }

    private static List<Long> memberIds(List<ScimMemberRequest> members) {
        if (members == null) {
            return List.of();
        }
        return members.stream()
                .map(member -> parseMemberId(member.value()))
                .toList();
    }

    private static long parseMemberId(String value) {
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            throw ScimException.invalidValue("member value is not a valid user id: " + value);
        }
    }

    private static ScimMemberResponse memberResponse(ScimGroupMember member) {
        return new ScimMemberResponse(Long.toString(member.accountId()), member.displayName(), "User");
    }

    private ScimGroupMapping() {
    }
}