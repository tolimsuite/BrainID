package cn.tolim.brainid.protocol.scim.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.domain.ScimUserDraft;
import org.junit.jupiter.api.Test;

class ScimUserMappingTest {

    private static final Instant CREATED = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant UPDATED = Instant.parse("2026-01-03T04:05:06Z");

    @Test
    void mapsUserToScimRepresentation() {
        ScimUser user = new ScimUser(42L, "alice", "Alice", true, "ext-1", 3, CREATED, UPDATED);

        ScimUserResponse response = ScimUserMapping.response(user);

        assertThat(response.schemas()).containsExactly("urn:ietf:params:scim:schemas:core:2.0:User");
        assertThat(response.id()).isEqualTo("42");
        assertThat(response.userName()).isEqualTo("alice");
        assertThat(response.displayName()).isEqualTo("Alice");
        assertThat(response.externalId()).isEqualTo("ext-1");
        assertThat(response.active()).isTrue();
        assertThat(response.meta().created()).isEqualTo(CREATED);
        assertThat(response.meta().lastModified()).isEqualTo(UPDATED);
        assertThat(response.meta().resourceType()).isEqualTo("User");
        assertThat(response.meta().version()).isEqualTo("W/\"3\"");
        assertThat(response.meta().location()).isEqualTo(ApiVersion.path("scim/v2/Users/42"));
    }

    @Test
    void mapsCreateAndReplaceRequestsToDrafts() {
        ScimUserCreateRequest create = new ScimUserCreateRequest(
                List.of("urn:ietf:params:scim:schemas:core:2.0:User"), "alice", "Alice", true, "ext-1");
        ScimUserReplaceRequest replace = new ScimUserReplaceRequest(
                List.of("urn:ietf:params:scim:schemas:core:2.0:User"), "bob", null, false, null);

        assertThat(ScimUserMapping.draft(create))
                .isEqualTo(new ScimUserDraft("alice", "Alice", true, "ext-1"));
        assertThat(ScimUserMapping.draft(replace))
                .isEqualTo(new ScimUserDraft("bob", null, false, null));
    }

    @Test
    void buildsListResponseWithPagingMetadata() {
        ScimPage page = new ScimPage(2, 1);
        ScimPageResult<ScimUser> result = new ScimPageResult<>(
                List.of(new ScimUser(42L, "alice", "Alice", true, null, 0, CREATED, UPDATED)), 5);

        ScimListResponse<ScimUserResponse> response = ScimUserMapping.listResponse(result, page);

        assertThat(response.schemas())
                .containsExactly("urn:ietf:params:scim:api:messages:2.0:ListResponse");
        assertThat(response.totalResults()).isEqualTo(5);
        assertThat(response.startIndex()).isEqualTo(2);
        assertThat(response.itemsPerPage()).isEqualTo(1);
        assertThat(response.resources()).singleElement().satisfies(user -> {
            assertThat(user.id()).isEqualTo("42");
            assertThat(user.meta().version()).isEqualTo("W/\"0\"");
        });
    }
}