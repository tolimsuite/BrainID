package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.domain.ScimUserDraft;

public final class ScimUserMapping {

    public static final String USER_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:User";

    public static ScimUserDraft draft(ScimUserCreateRequest request) {
        return new ScimUserDraft(
                request.userName(), request.displayName(), request.active(), request.externalId());
    }

    public static ScimUserDraft draft(ScimUserReplaceRequest request) {
        return new ScimUserDraft(
                request.userName(), request.displayName(), request.active(), request.externalId());
    }

    public static ScimUserResponse response(ScimUser user) {
        return new ScimUserResponse(
                List.of(USER_SCHEMA),
                Long.toString(user.accountId()),
                user.externalId(),
                user.userName(),
                user.displayName(),
                user.active(),
                new ScimMeta(
                        user.createdAt(),
                        user.updatedAt(),
                        location(user.accountId()),
                        "User",
                        ScimETags.version(user.version())));
    }

    public static ScimListResponse<ScimUserResponse> listResponse(
            ScimPageResult<ScimUser> result, ScimPage page) {
        List<ScimUserResponse> responses = result.items().stream()
                .map(ScimUserMapping::response)
                .toList();
        return ScimListResponse.of(responses, result.totalResults(), page.startIndex());
    }

    public static String location(long accountId) {
        return ApiVersion.path("scim/v2/Users/" + accountId);
    }

    private ScimUserMapping() {
    }
}