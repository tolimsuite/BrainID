package cn.tolim.brainid.synchronizer.feishu.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.feishu.error.FeishuCursorException;
import cn.tolim.brainid.synchronizer.feishu.error.FeishuDirectoryException;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuUserPage;
import cn.tolim.brainid.synchronizer.feishu.source.ScriptedFeishuDirectoryClient.FetchCall;
import com.lark.oapi.service.contact.v3.model.User;
import com.lark.oapi.service.contact.v3.model.UserStatus;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class FeishuDirectorySourceTest {

    private static final String ROOT_DEPARTMENT = "0";

    @Test
    void reportsFeishuAsProvider() {
        FeishuDirectorySource source =
                new FeishuDirectorySource(new ScriptedFeishuDirectoryClient(), ROOT_DEPARTMENT);

        assertThat(source.provider()).isEqualTo("feishu");
    }

    @Test
    void mapsUnionIdAndFallsBackToOpenId() {
        User unionUser = User.newBuilder()
                .unionId("on_union_1")
                .openId("ou_open_1")
                .build();
        User openUser = User.newBuilder()
                .openId("ou_open_2")
                .build();
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(unionUser, openUser), null));

        DirectoryPage page = source(client).fetch(null);

        assertThat(page.users())
                .extracting(user -> user.profile().identity())
                .containsExactly(
                        new ExternalIdentity("feishu", "on_union_1"),
                        new ExternalIdentity("feishu", "ou_open_2"));
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void treatsUserWithoutStatusAsActive() {
        DirectoryUser user = onlyUser(User.newBuilder().unionId("on_union_1").build());

        assertThat(user.active()).isTrue();
    }

    @Test
    void keepsUserWithAllFalseStatusFlagsActive() {
        UserStatus status = UserStatus.newBuilder()
                .isResigned(false)
                .isFrozen(false)
                .isActivated(true)
                .isExited(false)
                .isUnjoin(false)
                .build();
        DirectoryUser user = onlyUser(User.newBuilder().unionId("on_union_1").status(status).build());

        assertThat(user.active()).isTrue();
    }

    @Test
    void marksUserInactiveForEveryInactiveStatusFlag() {
        Map<String, UserStatus> statuses = new LinkedHashMap<>();
        statuses.put("resigned", UserStatus.newBuilder().isResigned(true).build());
        statuses.put("frozen", UserStatus.newBuilder().isFrozen(true).build());
        statuses.put("exited", UserStatus.newBuilder().isExited(true).build());
        statuses.put("unjoin", UserStatus.newBuilder().isUnjoin(true).build());
        statuses.put("not activated", UserStatus.newBuilder().isActivated(false).build());

        statuses.forEach((flag, status) -> {
            DirectoryUser user = onlyUser(
                    User.newBuilder().unionId("on_union_1").status(status).build());

            assertThat(user.active()).as("status flag %s", flag).isFalse();
        });
    }

    @Test
    void traversesTheRootAndEveryDescendantDepartment() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1", "od-2")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), "token-1"))
                .page(ROOT_DEPARTMENT, "token-1", new FeishuUserPage(List.of(user("on_2")), null))
                .page("od-1", null, new FeishuUserPage(List.of(user("on_3")), null))
                .page("od-2", null, new FeishuUserPage(List.of(user("on_4")), null));

        List<DirectoryPage> pages = drain(source(client));

        assertThat(pages).hasSize(4);
        assertThat(pages.getLast().nextCursor()).isNull();
        assertThat(externalIds(pages)).containsExactly("on_1", "on_2", "on_3", "on_4");
        assertThat(client.fetches()).containsExactly(
                new FetchCall(ROOT_DEPARTMENT, null),
                new FetchCall(ROOT_DEPARTMENT, "token-1"),
                new FetchCall("od-1", null),
                new FetchCall("od-2", null));
        assertThat(client.departmentQueries()).containsExactly(ROOT_DEPARTMENT);
    }

    @Test
    void skipsUsersAlreadySeenInAnotherDepartment() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(
                        List.of(user("on_shared"), user("on_1")), null))
                .page("od-1", null, new FeishuUserPage(
                        List.of(user("on_shared"), user("on_2")), null));

        List<DirectoryPage> pages = drain(source(client));

        assertThat(externalIds(pages)).containsExactly("on_shared", "on_1", "on_2");
        assertThat(pages.get(1).users())
                .extracting(user -> user.profile().identity().externalId())
                .containsExactly("on_2");
    }

    @Test
    void failsOnUserWithoutStableIdentity() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(
                        List.of(User.newBuilder().name("Synthetic User").build()), null));

        assertThatThrownBy(() -> source(client).fetch(null))
                .isInstanceOf(FeishuDirectoryException.class)
                .hasMessage("feishu department 0 contains a user without a stable identity")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void failsWhenTheDepartmentTreeRepeatsADepartment() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1", ROOT_DEPARTMENT);

        assertThatThrownBy(() -> source(client).fetch(null))
                .isInstanceOf(FeishuDirectoryException.class)
                .hasMessageContaining("repeats department 0");
    }

    @Test
    void failsOnRepeatedUserPageToken() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), "token-1"))
                .page(ROOT_DEPARTMENT, "token-1", new FeishuUserPage(List.of(user("on_2")), "token-1"));

        assertThatThrownBy(() -> drain(source(client)))
                .isInstanceOf(FeishuDirectoryException.class)
                .hasMessageContaining("repeated page token");
    }

    @Test
    void failsWhenAUserPageAdvancesToAnEarlierToken() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), "token-1"))
                .page(ROOT_DEPARTMENT, "token-1", new FeishuUserPage(List.of(user("on_2")), "token-2"))
                .page(ROOT_DEPARTMENT, "token-2", new FeishuUserPage(List.of(user("on_3")), "token-1"));
        FeishuDirectorySource source = source(client);

        assertThatThrownBy(() -> drain(source))
                .isInstanceOf(FeishuDirectoryException.class)
                .hasMessageContaining("repeated page token");
    }

    @Test
    void rejectsCursorThatIsNotVersionedJson() {
        FeishuDirectorySource source = source(new ScriptedFeishuDirectoryClient());
        String cursor = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("not-a-cursor".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> source.fetch(cursor))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void rejectsCursorAfterTheRunCompleted() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), null))
                .page("od-1", null, new FeishuUserPage(List.of(user("on_2")), null));
        FeishuDirectorySource source = source(client);

        List<DirectoryPage> pages = drain(source);
        String lastCursor = pages.get(pages.size() - 2).nextCursor();

        assertThatThrownBy(() -> source.fetch(lastCursor))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("does not match an active synchronization run");
    }

    @Test
    void rejectsCursorFromAPreviousRun() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), null))
                .page("od-1", null, new FeishuUserPage(List.of(user("on_2")), null));
        FeishuDirectorySource source = source(client);

        String firstRunCursor = source.fetch(null).nextCursor();
        String secondRunCursor = source.fetch(null).nextCursor();

        assertThatThrownBy(() -> source.fetch(firstRunCursor))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("different synchronization run");
        assertThat(source.fetch(secondRunCursor).nextCursor()).isNull();
        assertThat(firstRunCursor).isNotEqualTo(secondRunCursor);
    }

    @Test
    void rejectsReusedCursor() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1", "od-2")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), null))
                .page("od-1", null, new FeishuUserPage(List.of(user("on_2")), null))
                .page("od-2", null, new FeishuUserPage(List.of(user("on_3")), null));
        FeishuDirectorySource source = source(client);

        String cursor = source.fetch(null).nextCursor();
        source.fetch(cursor);

        assertThatThrownBy(() -> source.fetch(cursor))
                .isInstanceOf(FeishuCursorException.class)
                .hasMessageContaining("not the next page");
    }

    @Test
    void encodesCursorAsVersionedBase64UrlJson() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .departments(ROOT_DEPARTMENT, "od-1")
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user("on_1")), "token-1"))
                .page(ROOT_DEPARTMENT, "token-1", new FeishuUserPage(List.of(user("on_2")), null))
                .page("od-1", null, new FeishuUserPage(List.of(user("on_3")), null));

        String cursor = source(client).fetch(null).nextCursor();

        assertThat(cursor).matches("[A-Za-z0-9_-]+");
        JsonNode decoded = new JsonMapper().readTree(Base64.getUrlDecoder().decode(cursor));
        assertThat(decoded.get("v").intValue()).isEqualTo(1);
        assertThat(decoded.get("run").stringValue()).isNotBlank();
        assertThat(decoded.get("d").intValue()).isZero();
        assertThat(decoded.get("t").stringValue()).isEqualTo("token-1");
    }

    @Test
    void finishesWithNullCursorForAnEmptyRootDepartment() {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(), null));

        DirectoryPage page = source(client).fetch(null);

        assertThat(page.users()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }

    private static FeishuDirectorySource source(ScriptedFeishuDirectoryClient client) {
        return new FeishuDirectorySource(client, ROOT_DEPARTMENT);
    }

    private static List<DirectoryPage> drain(FeishuDirectorySource source) {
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

    private static User user(String unionId) {
        return User.newBuilder().unionId(unionId).name("Synthetic User").build();
    }

    private static DirectoryUser onlyUser(User user) {
        ScriptedFeishuDirectoryClient client = new ScriptedFeishuDirectoryClient()
                .page(ROOT_DEPARTMENT, null, new FeishuUserPage(List.of(user), null));

        DirectoryPage page = source(client).fetch(null);

        assertThat(page.users()).hasSize(1);
        return page.users().getFirst();
    }
}