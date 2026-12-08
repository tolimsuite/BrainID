package cn.tolim.brainid.synchronizer.dingtalk.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkCursorException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkDirectoryException;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DingTalkDirectorySourceTest {

    @Test
    void reportsDingTalkAsProvider() {
        DingTalkDirectorySource source = new DingTalkDirectorySource(
                new ScriptedDingTalkDirectoryClient(), 1, 100, "zh_CN");

        assertThat(source.provider()).isEqualTo("dingtalk");
    }

    @Test
    void traversesAllDepartmentsAndUserPages() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2, 3)
                .department(2, 4)
                .page(1, 0, page(false, 0, user("user-1", null)))
                .page(2, 0, page(true, 7, user("user-2", null)))
                .page(2, 7, page(false, 0, user("user-3", null)))
                .page(3, 0, page(false, 0, user("user-4", null)))
                .page(4, 0, page(false, 0));

        List<DirectoryPage> pages = drain(new DingTalkDirectorySource(client, 1, 25, "en_US"));

        assertThat(pages).hasSize(5);
        assertThat(pages.getLast().nextCursor()).isNull();
        assertThat(externalIds(pages)).containsExactly("user-1", "user-2", "user-3", "user-4");
        assertThat(client.queries())
                .extracting(DingTalkUserQuery::departmentId)
                .containsExactly(1L, 2L, 2L, 3L, 4L);
        assertThat(client.queries()).allSatisfy(query -> {
            assertThat(query.size()).isEqualTo(25);
            assertThat(query.language()).isEqualTo("en_US");
            assertThat(query.orderField()).isEqualTo("custom");
        });
    }

    @Test
    void skipsUsersAlreadySeenInAnotherDepartment() {
        DingTalkTopUser shared = user("user-shared", "union-shared");
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2)
                .page(1, 0, page(false, 0, shared, user("user-1", null)))
                .page(2, 0, page(false, 0, shared, user("user-2", null)));

        List<DirectoryPage> pages = drain(new DingTalkDirectorySource(client, 1, 100, "zh_CN"));

        assertThat(pages).hasSize(2);
        assertThat(pages.get(0).users())
                .extracting(user -> user.profile().identity().externalId())
                .containsExactly("union-shared", "user-1");
        assertThat(pages.get(1).users())
                .extracting(user -> user.profile().identity().externalId())
                .containsExactly("user-2");
    }

    @Test
    void mapsActiveAndContactFields() {
        DingTalkTopUser active = new DingTalkTopUser(
                "user-active", "union-active", "Alice", "Alice@Example.COM", "13800000000", Boolean.TRUE);
        DingTalkTopUser inactive = new DingTalkTopUser(
                "user-inactive", null, "Bob", null, null, Boolean.FALSE);
        DingTalkTopUser missingActive = new DingTalkTopUser(
                "user-missing", null, "Carol", null, null, null);
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(false, 0, active, inactive, missingActive));

        DirectoryPage page = new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null);

        assertThat(page.users()).hasSize(3);
        DirectoryUser mapped = page.users().getFirst();
        assertThat(mapped.active()).isTrue();
        assertThat(mapped.profile().identity())
                .isEqualTo(new ExternalIdentity("dingtalk", "union-active"));
        assertThat(mapped.profile().displayName()).isEqualTo("Alice");
        assertThat(mapped.profile().email()).isEqualTo("alice@example.com");
        assertThat(mapped.profile().phone()).isEqualTo("13800000000");
        assertThat(page.users().get(1).active()).isFalse();
        assertThat(page.users().get(2).active()).isFalse();
    }

    @Test
    void fallsBackToUserIdWhenUnionIdIsAbsent() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(false, 0, user("user-fallback", null)));

        DirectoryPage page = new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null);

        assertThat(page.users().getFirst().profile().identity())
                .isEqualTo(new ExternalIdentity("dingtalk", "user-fallback"));
    }

    @Test
    void failsOnUserWithoutStableIdentity() {
        DingTalkTopUser malformed = new DingTalkTopUser(null, "  ", "No Id", null, null, Boolean.TRUE);
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(false, 0, malformed));

        assertThatThrownBy(() -> new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null))
                .isInstanceOf(DingTalkDirectoryException.class)
                .hasMessage("dingtalk department 1 contains a user without a stable identity")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void failsOnRepeatedUserCursor() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(true, 0, user("user-1", null)));

        assertThatThrownBy(() -> new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null))
                .isInstanceOf(DingTalkDirectoryException.class)
                .hasMessageContaining("repeated cursor 0")
                .hasMessageContaining("department 1");
    }

    @Test
    void failsWhenUserCursorCyclesBackToEarlierPage() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(true, 5, user("user-1", null)))
                .page(1, 5, page(true, 3, user("user-2", null)))
                .page(1, 3, page(true, 5, user("user-3", null)));
        DingTalkDirectorySource source = new DingTalkDirectorySource(client, 1, 100, "zh_CN");

        assertThatThrownBy(() -> drain(source))
                .isInstanceOf(DingTalkDirectoryException.class)
                .hasMessageContaining("repeated cursor 5")
                .hasMessageContaining("department 1");
    }

    @Test
    void failsWhenDepartmentTreeRepeatsDepartment() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2)
                .department(2, 1);

        assertThatThrownBy(() -> new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null))
                .isInstanceOf(DingTalkDirectoryException.class)
                .hasMessageContaining("repeats department 1");
    }

    @Test
    void rejectsCursorThatIsNotVersionedJson() {
        DingTalkDirectorySource source = new DingTalkDirectorySource(
                new ScriptedDingTalkDirectoryClient(), 1, 100, "zh_CN");
        String cursor = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("not-a-cursor".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> source.fetch(cursor))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void rejectsCursorAfterRunCompleted() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2)
                .page(1, 0, page(false, 0, user("user-1", null)))
                .page(2, 0, page(false, 0, user("user-2", null)));
        DingTalkDirectorySource source = new DingTalkDirectorySource(client, 1, 100, "zh_CN");

        List<DirectoryPage> pages = drain(source);
        String lastCursor = pages.get(pages.size() - 2).nextCursor();

        assertThatThrownBy(() -> source.fetch(lastCursor))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("does not match an active synchronization run");
    }

    @Test
    void rejectsCursorFromPreviousRun() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2)
                .page(1, 0, page(false, 0, user("user-1", null)))
                .page(2, 0, page(false, 0, user("user-2", null)));
        DingTalkDirectorySource source = new DingTalkDirectorySource(client, 1, 100, "zh_CN");

        String firstRunCursor = source.fetch(null).nextCursor();
        source.fetch(null);

        assertThatThrownBy(() -> source.fetch(firstRunCursor))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("different synchronization run");
    }

    @Test
    void rejectsReusedCursor() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2, 3)
                .page(1, 0, page(false, 0, user("user-1", null)))
                .page(2, 0, page(false, 0, user("user-2", null)))
                .page(3, 0, page(false, 0, user("user-3", null)));
        DingTalkDirectorySource source = new DingTalkDirectorySource(client, 1, 100, "zh_CN");

        String cursor = source.fetch(null).nextCursor();
        source.fetch(cursor);

        assertThatThrownBy(() -> source.fetch(cursor))
                .isInstanceOf(DingTalkCursorException.class)
                .hasMessageContaining("not the next page");
    }

    @Test
    void encodesCursorAsVersionedBase64UrlJson() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .department(1, 2)
                .page(1, 0, page(false, 0, user("user-1", null)))
                .page(2, 0, page(false, 0, user("user-2", null)));

        String cursor = new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null).nextCursor();

        assertThat(cursor).matches("[A-Za-z0-9_-]+");
        JsonNode decoded = new JsonMapper().readTree(
                Base64.getUrlDecoder().decode(cursor));
        assertThat(decoded.get("v").intValue()).isEqualTo(1);
        assertThat(decoded.get("run").stringValue()).isNotBlank();
        assertThat(decoded.get("d").intValue()).isEqualTo(1);
        assertThat(decoded.get("c").intValue()).isZero();
    }

    @Test
    void finishesWithNullCursorForEmptyRootDepartment() {
        ScriptedDingTalkDirectoryClient client = new ScriptedDingTalkDirectoryClient()
                .page(1, 0, page(false, 0));

        DirectoryPage page = new DingTalkDirectorySource(client, 1, 100, "zh_CN").fetch(null);

        assertThat(page.users()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    private static List<DirectoryPage> drain(DingTalkDirectorySource source) {
        List<DirectoryPage> pages = new ArrayList<>();
        String cursor = null;
        while (true) {
            DirectoryPage page = source.fetch(cursor);
            pages.add(page);
            cursor = page.nextCursor();
            if (cursor == null) {
                return pages;
            }
            if (pages.size() > 100) {
                throw new AssertionError("directory source did not finish");
            }
        }
    }

    private static List<String> externalIds(List<DirectoryPage> pages) {
        return pages.stream()
                .flatMap(page -> page.users().stream())
                .map(user -> user.profile().identity().externalId())
                .toList();
    }

    private static DingTalkUserPage page(boolean hasMore, long nextCursor, DingTalkTopUser... users) {
        return new DingTalkUserPage(List.of(users), hasMore, nextCursor);
    }

    private static DingTalkTopUser user(String userId, String unionId) {
        return new DingTalkTopUser(userId, unionId, "Synthetic User", null, null, Boolean.TRUE);
    }
}