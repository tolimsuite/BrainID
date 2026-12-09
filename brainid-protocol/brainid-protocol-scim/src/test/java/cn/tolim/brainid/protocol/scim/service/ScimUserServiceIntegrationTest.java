package cn.tolim.brainid.protocol.scim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchTarget;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.domain.ScimUserAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimUserDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimUserFilter;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.protocol.scim.support.ScimDatabase;
import cn.tolim.brainid.protocol.scim.support.ScimRepositories;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScimUserServiceIntegrationTest {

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
    void createsUserWithExternalId() {
        ScimUser user = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, "ext-1"));

        assertThat(user.userName()).isEqualTo("alice");
        assertThat(user.displayName()).isEqualTo("Alice");
        assertThat(user.active()).isTrue();
        assertThat(user.externalId()).isEqualTo("ext-1");
        assertThat(user.version()).isZero();
        assertThat(repositories.attributes.findExternalId(user.accountId())).contains("ext-1");
    }

    @Test
    void createsInactiveUserWithDisabledAccount() {
        ScimUser user = repositories.users.create(
                new ScimUserDraft("alice", "Alice", false, null));

        assertThat(user.active()).isFalse();
        assertThat(repositories.accounts.findAccount(user.accountId()).orElseThrow().status())
                .isEqualTo(AccountStatus.DISABLED);
    }

    @Test
    void rejectsDuplicateUserNameIgnoringCase() {
        repositories.users.create(new ScimUserDraft("alice", "Alice", true, null));

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repositories.users.create(
                        new ScimUserDraft("ALICE", "Other", true, null)))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo("LOGIN_NAME_TAKEN"));
    }

    @Test
    void rejectsDuplicateExternalId() {
        repositories.users.create(new ScimUserDraft("alice", "Alice", true, "ext-1"));

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repositories.users.create(
                        new ScimUserDraft("bob", "Bob", true, "ext-1")))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.UNIQUENESS));
    }

    @Test
    void filtersUsersByUserNameDisplayNameActiveAndExternalId() {
        ScimUser alice = repositories.users.create(
                new ScimUserDraft("alice", "Alice Smith", true, "ext-alice"));
        repositories.users.create(new ScimUserDraft("bob", "Bob Jones", true, null));
        ScimUser carol = repositories.users.create(
                new ScimUserDraft("carol", "Carol Smith", false, null));

        assertThat(list(filter(ScimUserAttribute.USER_NAME, ScimFilterOperator.EQ, "ALICE")).items())
                .extracting(ScimUser::accountId).containsExactly(alice.accountId());
        assertThat(list(filter(ScimUserAttribute.DISPLAY_NAME, ScimFilterOperator.EQ, "bob jones")).items())
                .extracting(ScimUser::userName).containsExactly("bob");
        assertThat(list(filter(ScimUserAttribute.DISPLAY_NAME, ScimFilterOperator.CO, "smith")).items())
                .extracting(ScimUser::userName).containsExactly("alice", "carol");
        assertThat(list(filter(ScimUserAttribute.ACTIVE, ScimFilterOperator.EQ, "false")).items())
                .extracting(ScimUser::accountId).containsExactly(carol.accountId());
        assertThat(list(filter(ScimUserAttribute.EXTERNAL_ID, ScimFilterOperator.EQ, "ext-alice")).items())
                .extracting(ScimUser::userName).containsExactly("alice");
        assertThat(list(filter(ScimUserAttribute.EXTERNAL_ID, ScimFilterOperator.EQ, "missing")).items())
                .isEmpty();
    }

    @Test
    void filtersUsersByIdAndSupportsAZeroCountPage() {
        ScimUser alice = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, null));
        repositories.users.create(new ScimUserDraft("bob", "Bob", true, null));

        assertThat(list(filter(ScimUserAttribute.ID, ScimFilterOperator.EQ,
                Long.toString(alice.accountId()))).items())
                .extracting(ScimUser::userName).containsExactly("alice");

        ScimPageResult<ScimUser> countOnly =
                repositories.users.list(Optional.empty(), new ScimPage(1, 0));

        assertThat(countOnly.totalResults()).isEqualTo(2);
        assertThat(countOnly.items()).isEmpty();
    }

    @Test
    void rejectsANonNumericIdFilterValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> list(filter(ScimUserAttribute.ID, ScimFilterOperator.EQ, "alice")))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER);
                    assertThat(exception.type().scimType()).isEqualTo("invalidFilter");
                });
    }

    @Test
    void paginatesUsers() {
        repositories.users.create(new ScimUserDraft("alice", "Alice", true, null));
        repositories.users.create(new ScimUserDraft("bob", "Bob", true, null));
        repositories.users.create(new ScimUserDraft("carol", "Carol", true, null));

        ScimPageResult<ScimUser> page = repositories.users.list(Optional.empty(), new ScimPage(2, 1));

        assertThat(page.totalResults()).isEqualTo(3);
        assertThat(page.items()).extracting(ScimUser::userName).containsExactly("bob");
    }

    @Test
    void getsUserByAccountId() {
        ScimUser alice = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, null));

        assertThat(repositories.users.get(alice.accountId()).userName()).isEqualTo("alice");
    }

    @Test
    void replacesProfileActiveStateAndExternalId() {
        ScimUser created = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, "ext-1"));

        ScimUser replaced = repositories.users.replace(
                created.accountId(), new ScimUserDraft("alice", null, false, null), null);

        assertThat(replaced.displayName()).isNull();
        assertThat(replaced.active()).isFalse();
        assertThat(replaced.externalId()).isNull();
        assertThat(replaced.version()).isEqualTo(2);
        assertThat(repositories.attributes.findExternalId(created.accountId())).isEmpty();
    }

    @Test
    void rejectsUserNameChangeAndStaleVersion() {
        ScimUser created = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, null));

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> repositories.users.replace(
                        created.accountId(), new ScimUserDraft("bob", null, true, null), null))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.MUTABILITY);
                    assertThat(exception.type().scimType()).isEqualTo("mutability");
                });
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> repositories.users.replace(
                        created.accountId(), new ScimUserDraft("alice", "Alice", true, null), 5))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.PRECONDITION_FAILED);
                    assertThat(exception.type().status()).isEqualTo(412);
                });
    }

    @Test
    void patchesDisplayNameActiveAndExternalId() {
        ScimUser created = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, "ext-1"));

        ScimUser patched = repositories.users.patch(created.accountId(), List.of(
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.DISPLAY_NAME,
                        new ScimPatchValue.TextValue("Alice Cooper")),
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.ACTIVE,
                        new ScimPatchValue.BooleanValue(false)),
                new ScimPatchOperation(
                        ScimPatchOp.REMOVE, ScimPatchTarget.EXTERNAL_ID, new ScimPatchValue.Absent())), null);

        assertThat(patched.displayName()).isEqualTo("Alice Cooper");
        assertThat(patched.active()).isFalse();
        assertThat(patched.externalId()).isNull();
        assertThat(repositories.attributes.findExternalId(created.accountId())).isEmpty();
    }

    @Test
    void deletesUserByDeactivatingTheAccount() {
        ScimUser created = repositories.users.create(
                new ScimUserDraft("alice", "Alice", true, null));

        repositories.users.delete(created.accountId(), null);

        Account account = repositories.accounts.findAccount(created.accountId()).orElseThrow();
        assertThat(account.status()).isEqualTo(AccountStatus.DISABLED);
        assertThat(repositories.users.get(created.accountId()).active()).isFalse();
        assertThat(list(filter(ScimUserAttribute.ACTIVE, ScimFilterOperator.EQ, "true")).items())
                .isEmpty();
    }

    @Test
    void rejectsUnknownUser() {
        repositories.accounts.createAccount(LoginName.of("stranger"), "Stranger");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repositories.users.get(999_999L));
    }

    private ScimPageResult<ScimUser> list(ScimUserFilter filter) {
        return repositories.users.list(Optional.of(filter), new ScimPage(1, 100));
    }

    private static ScimUserFilter filter(
            ScimUserAttribute attribute, ScimFilterOperator operator, String value) {
        return new ScimUserFilter(attribute, operator, value);
    }
}