package cn.tolim.brainid.protocol.scim.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupMember;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import org.junit.jupiter.api.Test;

class ScimGroupMappingTest {

    private static final Instant CREATED = Instant.parse("2026-01-02T03:04:05Z");

    @Test
    void mapsGroupToScimRepresentation() {
        ScimGroup group = new ScimGroup(
                7L,
                "Engineering",
                List.of(new ScimGroupMember(42L, "Alice"), new ScimGroupMember(43L, null)),
                2,
                CREATED,
                CREATED);

        ScimGroupResponse response = ScimGroupMapping.response(group);

        assertThat(response.schemas()).containsExactly("urn:ietf:params:scim:schemas:core:2.0:Group");
        assertThat(response.id()).isEqualTo("7");
        assertThat(response.displayName()).isEqualTo("Engineering");
        assertThat(response.members()).containsExactly(
                new ScimMemberResponse("42", "Alice", "User"),
                new ScimMemberResponse("43", null, "User"));
        assertThat(response.meta().resourceType()).isEqualTo("Group");
        assertThat(response.meta().version()).isEqualTo("W/\"2\"");
        assertThat(response.meta().location()).isEqualTo(ApiVersion.path("scim/v2/Groups/7"));
    }

    @Test
    void mapsRequestsToDraftsWithParsedMemberIds() {
        ScimGroupCreateRequest create = new ScimGroupCreateRequest(
                List.of("urn:ietf:params:scim:schemas:core:2.0:Group"),
                "Engineering",
                List.of(new ScimMemberRequest("42", "Alice", "User"), new ScimMemberRequest("43", null, null)));

        assertThat(ScimGroupMapping.draft(create))
                .isEqualTo(new ScimGroupDraft("Engineering", List.of(42L, 43L)));
        assertThat(ScimGroupMapping.draft(new ScimGroupReplaceRequest(null, "Finance", null)))
                .isEqualTo(new ScimGroupDraft("Finance", List.of()));
    }

    @Test
    void rejectsNonNumericMemberIds() {
        ScimGroupCreateRequest request = new ScimGroupCreateRequest(
                null, "Engineering", List.of(new ScimMemberRequest("alice", null, null)));

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimGroupMapping.draft(request))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE);
                    assertThat(exception.type().scimType()).isEqualTo("invalidValue");
                });
    }

    @Test
    void buildsListResponseWithPagingMetadata() {
        ScimPage page = new ScimPage(1, 10);
        ScimPageResult<ScimGroup> result = new ScimPageResult<>(
                List.of(new ScimGroup(7L, "Engineering", List.of(), 0, CREATED, CREATED)), 1);

        ScimListResponse<ScimGroupResponse> response = ScimGroupMapping.listResponse(result, page);

        assertThat(response.totalResults()).isEqualTo(1);
        assertThat(response.startIndex()).isEqualTo(1);
        assertThat(response.itemsPerPage()).isEqualTo(1);
        assertThat(response.resources()).singleElement()
                .extracting(ScimGroupResponse::displayName)
                .isEqualTo("Engineering");
    }
}