package cn.tolim.brainid.protocol.scim.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupFilter;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupMember;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchTarget;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.protocol.scim.support.ScimDatabase;
import cn.tolim.brainid.protocol.scim.support.ScimRepositories;
import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitStatus;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScimGroupServiceIntegrationTest {

    private static final ScimDatabase DATABASE = new ScimDatabase();
    private static final long ACTOR = 999_001L;

    private SqlSession session;
    private ScimRepositories repositories;
    private long tenantId;
    private ScimCaller caller;
    private Account alice;
    private Account bob;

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
        tenantId = createTenant("acme");
        caller = new ScimCaller(ACTOR, tenantId);
        alice = createMember("alice");
        bob = createMember("bob");
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsGroupWithMembers() {
        ScimGroup group = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of(alice.id(), bob.id())));

        assertThat(group.displayName()).isEqualTo("Engineering");
        assertThat(group.members()).containsExactly(
                new ScimGroupMember(alice.id(), "alice"),
                new ScimGroupMember(bob.id(), "bob"));
        assertThat(group.version()).isZero();
        OrgUnit unit = repositories.orgUnits.findById(group.orgUnitId()).orElseThrow();
        assertThat(unit.tenantId()).isEqualTo(tenantId);
        assertThat(unit.code()).isEqualTo("engineering");
        assertThat(unit.status()).isEqualTo(OrgUnitStatus.ACTIVE);
        assertThat(repositories.orgUnitMembers.listByOrgUnit(group.orgUnitId()))
                .extracting(member -> member.accountId())
                .containsExactly(alice.id(), bob.id());
    }

    @Test
    void allocatesDistinctCodesForTheSameDisplayName() {
        ScimGroup first = repositories.groups.create(caller, new ScimGroupDraft("Engineering", List.of()));
        ScimGroup second = repositories.groups.create(caller, new ScimGroupDraft("Engineering", List.of()));

        assertThat(first.orgUnitId()).isNotEqualTo(second.orgUnitId());
        assertThat(repositories.orgUnits.findById(second.orgUnitId()).orElseThrow().code())
                .isEqualTo("engineering-2");
    }

    @Test
    void replacesGroupNameAndMembers() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of(alice.id())));

        ScimGroup replaced = repositories.groups.replace(
                caller, created.orgUnitId(), new ScimGroupDraft("Platform", List.of(bob.id())), null);

        assertThat(replaced.displayName()).isEqualTo("Platform");
        assertThat(replaced.members()).containsExactly(new ScimGroupMember(bob.id(), "bob"));
        assertThat(replaced.version()).isEqualTo(1);
        assertThat(repositories.orgUnitMembers.listByOrgUnit(created.orgUnitId()))
                .extracting(member -> member.accountId())
                .containsExactly(bob.id());
    }

    @Test
    void patchesDisplayNameAndMembers() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of(alice.id())));

        ScimGroup patched = repositories.groups.patch(caller, created.orgUnitId(), List.of(
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.DISPLAY_NAME,
                        new ScimPatchValue.TextValue("Platform")),
                new ScimPatchOperation(
                        ScimPatchOp.ADD,
                        ScimPatchTarget.MEMBERS,
                        new ScimPatchValue.MemberValues(List.of(Long.toString(bob.id())))),
                new ScimPatchOperation(
                        ScimPatchOp.REMOVE,
                        ScimPatchTarget.MEMBERS,
                        new ScimPatchValue.MemberValues(List.of(Long.toString(alice.id()))))), null);

        assertThat(patched.displayName()).isEqualTo("Platform");
        assertThat(patched.members()).containsExactly(new ScimGroupMember(bob.id(), "bob"));
    }

    @Test
    void removesAllMembersOnPatchRemoveWithoutValue() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of(alice.id(), bob.id())));

        ScimGroup patched = repositories.groups.patch(caller, created.orgUnitId(), List.of(
                new ScimPatchOperation(
                        ScimPatchOp.REMOVE, ScimPatchTarget.MEMBERS, new ScimPatchValue.Absent())), null);

        assertThat(patched.members()).isEmpty();
    }

    @Test
    void deletesGroupByDisablingTheOrgUnit() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of()));

        repositories.groups.delete(caller, created.orgUnitId(), null);

        assertThat(repositories.orgUnits.findById(created.orgUnitId()).orElseThrow().status())
                .isEqualTo(OrgUnitStatus.DISABLED);
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repositories.groups.get(caller, created.orgUnitId()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.GROUP_NOT_FOUND));
        assertThat(repositories.groups.list(caller, Optional.empty(), new ScimPage(1, 10)).items())
                .isEmpty();
    }

    @Test
    void listsGroupsFilteredAndPaginated() {
        repositories.groups.create(caller, new ScimGroupDraft("Engineering", List.of()));
        repositories.groups.create(caller, new ScimGroupDraft("Finance", List.of()));
        repositories.groups.create(caller, new ScimGroupDraft("Sales", List.of()));

        ScimPageResult<ScimGroup> all = repositories.groups.list(caller, Optional.empty(), new ScimPage(1, 10));
        ScimPageResult<ScimGroup> filtered = repositories.groups.list(
                caller,
                Optional.of(new ScimGroupFilter(
                        ScimGroupAttribute.DISPLAY_NAME, ScimFilterOperator.CO, "NAN")),
                new ScimPage(1, 10));
        ScimPageResult<ScimGroup> page = repositories.groups.list(
                caller, Optional.empty(), new ScimPage(3, 2));

        assertThat(all.totalResults()).isEqualTo(3);
        assertThat(all.items()).extracting(ScimGroup::displayName)
                .containsExactly("Engineering", "Finance", "Sales");
        assertThat(filtered.items()).extracting(ScimGroup::displayName).containsExactly("Finance");
        assertThat(page.totalResults()).isEqualTo(3);
        assertThat(page.items()).extracting(ScimGroup::displayName).containsExactly("Sales");
    }

    @Test
    void filtersGroupsByIdAndSupportsAZeroCountPage() {
        ScimGroup engineering = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of()));
        repositories.groups.create(caller, new ScimGroupDraft("Finance", List.of()));

        ScimPageResult<ScimGroup> byId = repositories.groups.list(
                caller,
                Optional.of(new ScimGroupFilter(
                        ScimGroupAttribute.ID, ScimFilterOperator.EQ,
                        Long.toString(engineering.orgUnitId()))),
                new ScimPage(1, 10));
        ScimPageResult<ScimGroup> countOnly =
                repositories.groups.list(caller, Optional.empty(), new ScimPage(1, 0));

        assertThat(byId.totalResults()).isEqualTo(1);
        assertThat(byId.items()).extracting(ScimGroup::displayName).containsExactly("Engineering");
        assertThat(countOnly.totalResults()).isEqualTo(2);
        assertThat(countOnly.items()).isEmpty();
    }

    @Test
    void rejectsANonNumericIdFilterValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> repositories.groups.list(
                        caller,
                        Optional.of(new ScimGroupFilter(
                                ScimGroupAttribute.ID, ScimFilterOperator.EQ, "engineering")),
                        new ScimPage(1, 10)))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER);
                    assertThat(exception.type().scimType()).isEqualTo("invalidFilter");
                });
    }

    @Test
    void rejectsGroupOfAnotherTenant() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of()));
        long globexId = createTenant("globex");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repositories.groups.get(new ScimCaller(ACTOR, globexId), created.orgUnitId()));
    }

    @Test
    void rejectsMembersThatAreNotTenantMembers() {
        Account stranger = repositories.accounts.createAccount(LoginName.of("stranger"), "Stranger");

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> repositories.groups.create(
                        caller, new ScimGroupDraft("Engineering", List.of(stranger.id()))))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE);
                    assertThat(exception.type().scimType()).isEqualTo("invalidValue");
                });
    }

    @Test
    void rejectsStaleVersionOnReplace() {
        ScimGroup created = repositories.groups.create(
                caller, new ScimGroupDraft("Engineering", List.of()));

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> repositories.groups.replace(
                        caller, created.orgUnitId(), new ScimGroupDraft("Platform", List.of()), 4))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.PRECONDITION_FAILED));
    }

    private Account createMember(String loginName) {
        Account account = repositories.accounts.createAccount(LoginName.of(loginName), loginName);
        repositories.tenantMembers.add(tenantId, account.id());
        return account;
    }

    private long createTenant(String code) {
        Tenant tenant = repositories.tenants.create(TenantCode.of(code), code.toUpperCase());
        return tenant.id();
    }
}