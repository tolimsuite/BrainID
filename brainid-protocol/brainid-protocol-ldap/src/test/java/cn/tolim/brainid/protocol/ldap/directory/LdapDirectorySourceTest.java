package cn.tolim.brainid.protocol.ldap.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.protocol.ldap.LdapPropertiesBuilder;
import cn.tolim.brainid.protocol.ldap.LdapTestClient;
import cn.tolim.brainid.protocol.ldap.LdapTestDirectory;
import cn.tolim.brainid.protocol.ldap.ScriptedLdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.SearchResultEntry;
import org.junit.jupiter.api.Test;

class LdapDirectorySourceTest {

    @Test
    void reportsLdapAsProvider() {
        LdapDirectorySource source = new LdapDirectorySource(
                LdapPropertiesBuilder.create().build(), new ScriptedLdapDirectoryClient());

        assertThat(source.provider()).isEqualTo("ldap");
    }

    @Test
    void iteratesEveryPageUntilTheCursorIsExhausted() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            for (int index = 1; index <= 5; index++) {
                directory.addUser("user" + index, "User " + index, null, null, "password-" + index);
            }
            LdapProperties properties = LdapPropertiesBuilder.forDirectory(directory).pageSize(2).build();
            try (LdapTestClient client = new LdapTestClient(properties)) {
                LdapDirectorySource source = client.directorySource();
                List<String> externalIds = new ArrayList<>();
                List<Integer> pageSizes = new ArrayList<>();
                String cursor = null;
                do {
                    DirectoryPage page = source.fetch(cursor);
                    pageSizes.add(page.users().size());
                    page.users().forEach(user -> externalIds.add(user.profile().identity().externalId()));
                    cursor = page.nextCursor();
                    if (cursor != null) {
                        assertThat(cursor).startsWith("v1.");
                    }
                } while (cursor != null);

                assertThat(pageSizes).containsExactly(2, 2, 1);
                assertThat(externalIds)
                        .containsExactlyInAnyOrder("user1", "user2", "user3", "user4", "user5");
            }
        }
    }

    @Test
    void mapsTheConfiguredActiveAttribute() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addUser("alice", "Alice", null, null, "pw", new Attribute("employeeType", "active"));
            directory.addUser("bob", "Bob", null, null, "pw", new Attribute("employeeType", "disabled"));
            directory.addUser("carol", "Carol", null, null, "pw");
            LdapProperties properties = LdapPropertiesBuilder.forDirectory(directory)
                    .activeAttribute("employeeType")
                    .build();
            try (LdapTestClient client = new LdapTestClient(properties)) {
                DirectoryPage page = client.directorySource().fetch(null);

                Map<String, Boolean> activeByUser = page.users().stream()
                        .collect(Collectors.toMap(
                                user -> user.profile().identity().externalId(), DirectoryUser::active));
                assertThat(activeByUser).containsExactlyInAnyOrderEntriesOf(
                        Map.of("alice", true, "bob", false, "carol", true));
            }
        }
    }

    @Test
    void failsWhenAnEntryHasNoIdAttribute() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addEntry("cn=No Id," + LdapTestDirectory.BASE_DN, new Attribute("cn", "No Id"));
            LdapProperties properties = LdapPropertiesBuilder.forDirectory(directory)
                    .userSearchFilter("(cn={0})")
                    .build();
            try (LdapTestClient client = new LdapTestClient(properties)) {
                assertThatExceptionOfType(LdapDirectoryException.class)
                        .isThrownBy(() -> client.directorySource().fetch(null))
                        .satisfies(exception -> {
                            assertThat(exception.getCode()).isEqualTo(LdapErrorCodes.ENTRY_INVALID);
                            assertThat(exception.getMessage()).contains("uid");
                        });
            }
        }
    }

    @Test
    void rejectsMalformedCursorsBeforeSearchingTheDirectory() {
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient();
        LdapDirectorySource source = new LdapDirectorySource(LdapPropertiesBuilder.create().build(), client);

        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> source.fetch("v2.AQI"))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.PAGE_CURSOR_INVALID));
        assertThat(client.pageCalls()).isEmpty();
    }

    @Test
    void rejectsARepeatedServerCookie() {
        SearchResultEntry entry = new SearchResultEntry(
                "uid=alice,dc=example,dc=com", List.of(new Attribute("uid", "alice")));
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .page(new LdapSearchPage(List.of(entry), new byte[] {1, 2}))
                .page(new LdapSearchPage(List.of(entry), new byte[] {1, 2}));
        LdapDirectorySource source = new LdapDirectorySource(LdapPropertiesBuilder.create().build(), client);

        DirectoryPage firstPage = source.fetch(null);
        assertThat(firstPage.nextCursor()).isEqualTo("v1.AQI");
        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> source.fetch(firstPage.nextCursor()))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.PAGE_CURSOR_REPEATED));
        assertThat(client.pageCalls()).hasSize(2);
        assertThat(client.pageCalls().get(0).cookie()).isNull();
        assertThat(client.pageCalls().get(1).cookie()).containsExactly((byte) 0x01, (byte) 0x02);
    }

    @Test
    void requestsTheMappedAttributesIncludingTheActiveAttribute() {
        SearchResultEntry entry = new SearchResultEntry(
                "uid=alice,dc=example,dc=com", List.of(new Attribute("uid", "alice")));
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .page(new LdapSearchPage(List.of(entry), null));
        LdapProperties properties = LdapPropertiesBuilder.create()
                .activeAttribute("employeeType")
                .build();

        new LdapDirectorySource(properties, client).fetch(null);

        assertThat(client.pageCalls().getFirst().attributes())
                .containsExactly("uid", "cn", "mail", "mobile", "employeeType");
    }

    @Test
    void usesTheConfiguredPageSizeAndTheDirectoryFilter() {
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .page(new LdapSearchPage(List.of(), null));
        LdapProperties properties = LdapPropertiesBuilder.create()
                .userSearchFilter("(uid={0})")
                .pageSize(25)
                .build();

        new LdapDirectorySource(properties, client).fetch(null);

        ScriptedLdapDirectoryClient.PageCall call = client.pageCalls().getFirst();
        assertThat(call.pageSize()).isEqualTo(25);
        assertThat(call.filter().toString()).isEqualTo("(uid=*)");
    }

    @Test
    void keepsPagingWhenAPageHasNoEntriesButMoreResults() {
        SearchResultEntry entry = new SearchResultEntry(
                "uid=alice,dc=example,dc=com", List.of(new Attribute("uid", "alice")));
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .page(new LdapSearchPage(List.of(), new byte[] {0x0a}))
                .page(new LdapSearchPage(List.of(entry), null));
        LdapDirectorySource source = new LdapDirectorySource(LdapPropertiesBuilder.create().build(), client);

        DirectoryPage emptyPage = source.fetch(null);
        DirectoryPage finalPage = source.fetch(emptyPage.nextCursor());

        assertThat(emptyPage.users()).isEmpty();
        assertThat(emptyPage.nextCursor()).isEqualTo("v1.Cg");
        assertThat(finalPage.users()).hasSize(1);
        assertThat(finalPage.nextCursor()).isNull();
        assertThat(client.pageCalls().get(1).cookie()).containsExactly((byte) 0x0a);
    }

    @Test
    void finishesOnAnEmptyFinalPage() {
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .page(new LdapSearchPage(List.of(), null));
        LdapProperties properties = LdapPropertiesBuilder.create().build();

        DirectoryPage page = new LdapDirectorySource(properties, client).fetch(null);

        assertThat(page.users()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }
}