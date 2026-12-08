package cn.tolim.brainid.protocol.scim.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.auth.ScimCaller;
import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimGroup;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupFilter;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupMember;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitMember;
import cn.tolim.brainid.core.tenant.domain.OrgUnitStatus;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.repository.OrgUnitMemberRepository;
import cn.tolim.brainid.core.tenant.repository.OrgUnitRepository;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import org.springframework.transaction.annotation.Transactional;

public final class ScimGroupService {

    private static final int MAX_CODE_ATTEMPTS = 20;

    private final OrgUnitRepository orgUnits;
    private final OrgUnitMemberRepository orgUnitMembers;
    private final TenantMemberRepository tenantMembers;
    private final LocalAccountProvisioning accounts;

    public ScimGroupService(
            OrgUnitRepository orgUnits,
            OrgUnitMemberRepository orgUnitMembers,
            TenantMemberRepository tenantMembers,
            LocalAccountProvisioning accounts) {
        this.orgUnits = orgUnits;
        this.orgUnitMembers = orgUnitMembers;
        this.tenantMembers = tenantMembers;
        this.accounts = accounts;
    }

    public ScimPageResult<ScimGroup> list(ScimCaller caller, Optional<ScimGroupFilter> filter, ScimPage page) {
        Predicate<OrgUnit> matcher = matcher(filter);
        List<OrgUnit> groups = orgUnits.listByTenant(caller.tenantId()).stream()
                .filter(unit -> unit.status() == OrgUnitStatus.ACTIVE)
                .filter(matcher)
                .toList();
        long total = groups.size();
        int from = (int) Math.min(page.offset(), total);
        int to = Math.min(from + page.count(), groups.size());
        List<OrgUnit> selected = groups.subList(from, to);
        Map<Long, List<Long>> memberIds = memberIdsByGroup(
                selected.stream().map(OrgUnit::id).toList());
        List<ScimGroup> items = selected.stream()
                .map(unit -> toGroup(unit, memberIds.getOrDefault(unit.id(), List.of())))
                .toList();
        return new ScimPageResult<>(items, total);
    }

    public ScimGroup get(ScimCaller caller, long groupId) {
        OrgUnit unit = requireTenantGroup(caller, groupId);
        return toGroup(unit, currentMemberIds(groupId));
    }

    @Transactional
    public ScimGroup create(ScimCaller caller, ScimGroupDraft draft) {
        String displayName = requireDisplayName(draft.displayName());
        List<Long> memberIds = requireTenantMembers(caller.tenantId(), draft.memberIds());
        OrgUnit unit = orgUnits.create(
                caller.tenantId(), null, allocateCode(caller.tenantId(), displayName), displayName);
        for (Long accountId : memberIds) {
            orgUnitMembers.add(unit.id(), accountId);
        }
        return toGroup(unit, memberIds);
    }

    @Transactional
    public ScimGroup replace(
            ScimCaller caller, long groupId, ScimGroupDraft draft, Integer expectedVersion) {
        OrgUnit unit = requireTenantGroup(caller, groupId);
        requireVersion(unit.version(), expectedVersion);
        String displayName = requireDisplayName(draft.displayName());
        List<Long> memberIds = requireTenantMembers(caller.tenantId(), draft.memberIds());
        if (!displayName.equals(unit.name())) {
            unit = orgUnits.rename(groupId, displayName);
        }
        replaceMembers(groupId, memberIds);
        return toGroup(unit, memberIds);
    }

    @Transactional
    public ScimGroup patch(
            ScimCaller caller, long groupId, List<ScimPatchOperation> operations, Integer expectedVersion) {
        OrgUnit unit = requireTenantGroup(caller, groupId);
        requireVersion(unit.version(), expectedVersion);
        String displayName = unit.name();
        LinkedHashSet<Long> memberIds = new LinkedHashSet<>(currentMemberIds(groupId));
        for (ScimPatchOperation operation : operations) {
            switch (operation.target()) {
                case DISPLAY_NAME -> {
                    if (operation.op() == ScimPatchOp.REMOVE) {
                        throw ScimException.mutability("displayName cannot be removed");
                    }
                    displayName = requireDisplayName(text(operation));
                }
                case MEMBERS -> applyMembers(memberIds, operation);
                case USER_NAME, ACTIVE, EXTERNAL_ID -> throw ScimException.invalidPath(
                        "groups have no " + operation.target().pathName() + " attribute");
            }
        }
        if (!displayName.equals(unit.name())) {
            unit = orgUnits.rename(groupId, displayName);
        }
        List<Long> validated = requireTenantMembers(caller.tenantId(), List.copyOf(memberIds));
        replaceMembers(groupId, validated);
        return toGroup(unit, validated);
    }

    @Transactional
    public void delete(ScimCaller caller, long groupId, Integer expectedVersion) {
        OrgUnit unit = requireTenantGroup(caller, groupId);
        requireVersion(unit.version(), expectedVersion);
        if (unit.status() != OrgUnitStatus.DISABLED) {
            orgUnits.updateStatus(groupId, OrgUnitStatus.DISABLED);
        }
    }

    private OrgUnit requireTenantGroup(ScimCaller caller, long groupId) {
        OrgUnit unit = orgUnits.findById(groupId).orElseThrow(() -> groupNotFound(groupId));
        if (unit.tenantId() != caller.tenantId() || unit.status() != OrgUnitStatus.ACTIVE) {
            throw groupNotFound(groupId);
        }
        return unit;
    }

    private List<Long> currentMemberIds(long groupId) {
        return orgUnitMembers.listByOrgUnit(groupId).stream()
                .map(OrgUnitMember::accountId)
                .toList();
    }

    private Map<Long, List<Long>> memberIdsByGroup(List<Long> groupIds) {
        Map<Long, List<Long>> memberIds = new LinkedHashMap<>();
        for (OrgUnitMember member : orgUnitMembers.listByOrgUnits(groupIds)) {
            memberIds.computeIfAbsent(member.orgUnitId(), key -> new ArrayList<>()).add(member.accountId());
        }
        return memberIds;
    }

    private ScimGroup toGroup(OrgUnit unit, List<Long> memberIds) {
        Map<Long, String> displayNames = new LinkedHashMap<>();
        for (Account account : accounts.findAccounts(memberIds)) {
            displayNames.put(account.id(), account.displayName());
        }
        List<ScimGroupMember> members = memberIds.stream()
                .distinct()
                .sorted()
                .map(accountId -> new ScimGroupMember(accountId, displayNames.get(accountId)))
                .toList();
        return new ScimGroup(
                unit.id(),
                unit.name(),
                members,
                unit.version(),
                unit.createdAt(),
                unit.updatedAt());
    }

    private List<Long> requireTenantMembers(long tenantId, List<Long> memberIds) {
        List<Long> distinct = memberIds.stream().distinct().toList();
        for (Long accountId : distinct) {
            boolean activeMember = tenantMembers.findByTenantAndAccount(tenantId, accountId)
                    .filter(member -> member.status() == TenantMemberStatus.ACTIVE)
                    .isPresent();
            if (!activeMember) {
                throw ScimException.invalidValue(
                        "member account is not a member of the tenant: " + accountId);
            }
        }
        return distinct;
    }

    private void replaceMembers(long groupId, List<Long> requestedAccountIds) {
        Set<Long> requested = new LinkedHashSet<>(requestedAccountIds);
        Set<Long> existing = new LinkedHashSet<>(currentMemberIds(groupId));
        for (Long accountId : requested) {
            if (!existing.contains(accountId)) {
                orgUnitMembers.add(groupId, accountId);
            }
        }
        for (Long accountId : existing) {
            if (!requested.contains(accountId)) {
                orgUnitMembers.remove(groupId, accountId);
            }
        }
    }

    private static void applyMembers(Set<Long> memberIds, ScimPatchOperation operation) {
        ScimPatchValue value = operation.value();
        if (operation.op() == ScimPatchOp.REMOVE) {
            if (value instanceof ScimPatchValue.Absent) {
                memberIds.clear();
                return;
            }
            memberIds.removeAll(memberAccountIds(value));
            return;
        }
        if (value instanceof ScimPatchValue.Absent) {
            throw ScimException.invalidValue("members requires a value");
        }
        Set<Long> requested = memberAccountIds(value);
        if (operation.op() == ScimPatchOp.REPLACE) {
            memberIds.clear();
        }
        memberIds.addAll(requested);
    }

    private static Set<Long> memberAccountIds(ScimPatchValue value) {
        if (!(value instanceof ScimPatchValue.MemberValues memberValues)) {
            throw ScimException.invalidValue("members requires a list of member values");
        }
        Set<Long> accountIds = new LinkedHashSet<>();
        for (String raw : memberValues.values()) {
            accountIds.add(memberAccountId(raw));
        }
        return accountIds;
    }

    private static long memberAccountId(String raw) {
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            throw ScimException.invalidValue("member value is not a valid user id: " + raw);
        }
    }

    private static String requireDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw ScimException.invalidValue("displayName must not be blank");
        }
        return displayName.strip();
    }

    private static String text(ScimPatchOperation operation) {
        if (!(operation.value() instanceof ScimPatchValue.TextValue textValue)) {
            throw ScimException.invalidValue(
                    operation.target().pathName() + " requires a string value");
        }
        return textValue.text();
    }

    private String allocateCode(long tenantId, String displayName) {
        String base = ScimGroupCodes.code(displayName);
        for (int suffix = 1; suffix <= MAX_CODE_ATTEMPTS; suffix++) {
            String candidate = suffix == 1 ? base : base + "-" + suffix;
            if (orgUnits.findByTenantAndCode(tenantId, candidate).isEmpty()) {
                return candidate;
            }
        }
        throw ScimException.uniqueness(
                "no group code is available for display name \"" + displayName + "\"");
    }

    private static Predicate<OrgUnit> matcher(Optional<ScimGroupFilter> filter) {
        if (filter.isEmpty()) {
            return unit -> true;
        }
        ScimGroupFilter groupFilter = filter.get();
        return switch (groupFilter.attribute()) {
            case ID -> {
                long orgUnitId = filterId(groupFilter.value());
                yield unit -> unit.id() == orgUnitId;
            }
            case DISPLAY_NAME -> {
                String value = groupFilter.value().toLowerCase(Locale.ROOT);
                yield unit -> groupFilter.operator() == ScimFilterOperator.EQ
                        ? displayName(unit).equals(value)
                        : displayName(unit).contains(value);
            }
        };
    }

    private static String displayName(OrgUnit unit) {
        return unit.name() == null ? "" : unit.name().toLowerCase(Locale.ROOT);
    }

    private static long filterId(String rawId) {
        try {
            return Long.parseLong(rawId.strip());
        } catch (NumberFormatException e) {
            throw ScimException.invalidFilter("id filter value is not a valid group id: " + rawId);
        }
    }

    private static void requireVersion(int currentVersion, Integer expectedVersion) {
        if (expectedVersion != null && expectedVersion.intValue() != currentVersion) {
            throw ScimException.preconditionFailed(
                    "If-Match version " + expectedVersion + " does not match the current version " + currentVersion);
        }
    }

    private static NotFoundException groupNotFound(long groupId) {
        return new NotFoundException(ScimErrorCodes.GROUP_NOT_FOUND, "group not found: " + groupId);
    }
}