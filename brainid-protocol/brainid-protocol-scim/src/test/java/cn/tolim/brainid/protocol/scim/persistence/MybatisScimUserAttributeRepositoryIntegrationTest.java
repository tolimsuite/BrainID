package cn.tolim.brainid.protocol.scim.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.support.ScimDatabase;
import cn.tolim.brainid.protocol.scim.support.ScimRepositories;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MybatisScimUserAttributeRepositoryIntegrationTest {

    private static final ScimDatabase DATABASE = new ScimDatabase();

    private SqlSession session;
    private ScimRepositories repositories;

    @BeforeAll
    static void startDatabase() throws Exception {
        DATABASE.start();
    }

    @AfterAll
    static void stopDatabase() {
        DATABASE.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        DATABASE.clear();
        session = DATABASE.openSession();
        repositories = new ScimRepositories(session);
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void savesAndFindsExternalId() {
        Account account = createAccount("alice");

        repositories.attributes.save(account.id(), "ext-1");

        assertThat(repositories.attributes.findExternalId(account.id())).contains("ext-1");
        assertThat(repositories.attributes.findAccountIdByExternalId("ext-1"))
                .contains(account.id());
        assertThat(repositories.attributes.findAccountIdByExternalId("missing")).isEmpty();
    }

    @Test
    void replacesAndRemovesExternalId() {
        Account account = createAccount("alice");
        repositories.attributes.save(account.id(), "ext-1");

        repositories.attributes.save(account.id(), "ext-2");

        assertThat(repositories.attributes.findExternalId(account.id())).contains("ext-2");
        assertThat(repositories.attributes.findAccountIdByExternalId("ext-1")).isEmpty();

        repositories.attributes.remove(account.id());

        assertThat(repositories.attributes.findExternalId(account.id())).isEmpty();
        assertThat(repositories.attributes.findAccountIdByExternalId("ext-2")).isEmpty();
    }

    @Test
    void findsExternalIdsOfSeveralAccounts() {
        Account alice = createAccount("alice");
        Account bob = createAccount("bob");
        repositories.attributes.save(alice.id(), "ext-alice");
        repositories.attributes.save(bob.id(), "ext-bob");

        Map<Long, String> externalIds = repositories.attributes.findExternalIds(
                List.of(alice.id(), bob.id()));

        assertThat(externalIds).containsEntry(alice.id(), "ext-alice")
                .containsEntry(bob.id(), "ext-bob");
        assertThat(repositories.attributes.findExternalIds(List.of())).isEmpty();
    }

    @Test
    void rejectsDuplicateExternalId() {
        Account alice = createAccount("alice");
        Account bob = createAccount("bob");
        repositories.attributes.save(alice.id(), "ext-1");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repositories.attributes.save(bob.id(), "ext-1"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.UNIQUENESS));
        assertThat(repositories.attributes.findExternalId(bob.id())).isEmpty();
    }

    private Account createAccount(String loginName) {
        return repositories.accounts.createAccount(LoginName.of(loginName), loginName);
    }
}