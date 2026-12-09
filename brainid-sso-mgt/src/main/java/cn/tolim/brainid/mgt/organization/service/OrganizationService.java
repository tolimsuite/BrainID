package cn.tolim.brainid.mgt.organization.service;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.organization.domain.OrganizationStatus;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberMapper;
import cn.tolim.brainid.mgt.organization.web.OrganizationCreateRequest;
import cn.tolim.brainid.mgt.organization.web.OrganizationDeleteResult;
import cn.tolim.brainid.mgt.organization.web.OrganizationNode;
import cn.tolim.brainid.mgt.organization.web.OrganizationReorderRequest;
import cn.tolim.brainid.mgt.organization.web.OrganizationSessionsLogoutResult;
import cn.tolim.brainid.mgt.organization.web.OrganizationTreeResponse;
import cn.tolim.brainid.mgt.organization.web.OrganizationUpdateRequest;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.dao.DuplicateKeyException;

public final class OrganizationService {

    private static final String TARGET_TYPE = "organization";
    private static final Set<String> FILTER_STATUSES = Set.of("all", "normal", "disabled", "inherit");

    private final OrganizationMapper organizations;
    private final OrganizationMemberMapper members;
    private final LoginSessions sessions;
    private final AuditRecorder audit;

    public OrganizationService(
            OrganizationMapper organizations,
            OrganizationMemberMapper members,
            LoginSessions sessions,
            AuditRecorder audit) {
        this.organizations = organizations;
        this.members = members;
        this.sessions = sessions;
        this.audit = audit;
    }

    public OrganizationTreeResponse list(OrganizationFilter filter) {
        Snapshot snapshot = snapshot();
        Predicate<OrganizationEntity> matcher = matcher(snapshot, filter);
        Set<Long> visible = new HashSet<>();
        long matched = 0;
        for (OrganizationEntity entity : snapshot.byId().values()) {
            if (!matcher.test(entity)) {
                continue;
            }
            matched++;
            for (OrganizationEntity cursor = entity; cursor != null; ) {
                if (!visible.add(cursor.getId())) {
                    break;
                }
                cursor = cursor.getParentId() == null ? null : snapshot.byId().get(cursor.getParentId());
            }
        }
        List<OrganizationNode> items = buildNodes(snapshot, null, visible);
        return new OrganizationTreeResponse(matched, items);
    }

    public OrganizationNode create(OrganizationCreateRequest request) {
        String name = request.name().strip();
        String code = request.code().strip();
        OrganizationStatus status = request.status() == null
                ? OrganizationStatus.INHERIT
                : OrganizationStatus.fromValue(request.status());
        if (request.parentId() != null && organizations.selectById(request.parentId()) == null) {
            throw invalid("parent organization does not exist: " + request.parentId());
        }
        ensureCodeAvailable(code, null);
        OrganizationEntity entity = new OrganizationEntity();
        entity.setParentId(request.parentId());
        entity.setName(name);
        entity.setCode(code);
        entity.setStatus(status.value());
        entity.setSortOrder(nextSortOrder(request.parentId()));
        try {
            organizations.insert(entity);
        } catch (DuplicateKeyException e) {
            throw codeTaken(code);
        }
        audit.record("ORGANIZATION_CREATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(entity.getId()),
                Map.of("code", code, "parentId", Objects.toString(request.parentId(), ""),
                        "status", status.value()));
        return nodeAfterChange(entity.getId());
    }

    public OrganizationNode update(long id, OrganizationUpdateRequest request) {
        OrganizationEntity entity = require(id);
        String code = request.code().strip();
        ensureCodeAvailable(code, id);
        entity.setName(request.name().strip());
        entity.setCode(code);
        if (request.status() != null) {
            entity.setStatus(OrganizationStatus.fromValue(request.status()).value());
        }
        try {
            organizations.updateById(entity);
        } catch (DuplicateKeyException e) {
            throw codeTaken(code);
        }
        audit.record("ORGANIZATION_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id),
                Map.of("code", code, "status", entity.getStatus()));
        return nodeAfterChange(id);
    }

    public OrganizationDeleteResult delete(long id) {
        require(id);
        long removed = subtreeSize(snapshot(), id);
        organizations.deleteById(id);
        audit.record("ORGANIZATION_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id),
                Map.of("organizations", removed));
        return new OrganizationDeleteResult(removed);
    }

    public OrganizationDeleteResult batchDelete(List<Long> ids) {
        Snapshot snapshot = snapshot();
        Set<Long> selected = Set.copyOf(ids);
        List<Long> roots = ids.stream()
                .distinct()
                .filter(snapshot.byId()::containsKey)
                .filter(id -> !hasSelectedAncestor(snapshot, id, selected))
                .toList();
        long removed = roots.stream().mapToLong(id -> subtreeSize(snapshot, id)).sum();
        roots.forEach(organizations::deleteById);
        audit.record("ORGANIZATION_BATCH_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE,
                roots.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "organizations", removed));
        return new OrganizationDeleteResult(removed);
    }

    public void reorder(OrganizationReorderRequest request) {
        List<Long> orderedIds = request.orderedIds();
        if (orderedIds.stream().distinct().count() != orderedIds.size()) {
            throw invalid("orderedIds must not contain duplicates");
        }
        List<OrganizationEntity> found = organizations.selectBatchIds(orderedIds);
        if (found.size() != orderedIds.size()) {
            throw invalid("orderedIds must reference existing organizations");
        }
        for (OrganizationEntity entity : found) {
            if (!Objects.equals(entity.getParentId(), request.parentId())) {
                throw invalid("organization does not belong to the requested parent: " + entity.getId());
            }
        }
        for (int index = 0; index < orderedIds.size(); index++) {
            OrganizationEntity update = new OrganizationEntity();
            update.setId(orderedIds.get(index));
            update.setSortOrder(index);
            organizations.updateById(update);
        }
        audit.record("ORGANIZATION_REORDERED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Objects.toString(request.parentId(), "root"),
                Map.of("parentId", Objects.toString(request.parentId(), ""),
                        "organizations", orderedIds.size()));
    }

    public OrganizationSessionsLogoutResult logoutSessions(List<Long> ids) {
        Snapshot snapshot = snapshot();
        Set<Long> subtree = new HashSet<>();
        for (Long id : ids) {
            if (snapshot.byId().containsKey(id)) {
                collectSubtree(snapshot, id, subtree);
            }
        }
        if (subtree.isEmpty()) {
            return new OrganizationSessionsLogoutResult(0);
        }
        List<OrganizationMemberEntity> rows = members.selectList(Wrappers
                .<OrganizationMemberEntity>lambdaQuery()
                .in(OrganizationMemberEntity::getOrganizationId, subtree));
        Set<Long> accountIds = rows.stream()
                .map(OrganizationMemberEntity::getAccountId)
                .collect(Collectors.toSet());
        for (Long accountId : accountIds) {
            sessions.logoutAll(Long.toString(accountId));
        }
        audit.record("ORGANIZATION_SESSIONS_LOGGED_OUT", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("organizations", (long) subtree.size(), "accounts", accountIds.size()));
        return new OrganizationSessionsLogoutResult(accountIds.size());
    }

    public void writeCsv(OrganizationFilter filter, Writer writer) throws IOException {
        OrganizationTreeResponse tree = list(filter);
        Map<Long, String> codes = new HashMap<>();
        for (OrganizationEntity entity : snapshot().byId().values()) {
            codes.put(entity.getId(), entity.getCode());
        }
        writer.write("组织名称,组织编码,状态,组织用户总数,上级组织编码,排序\n");
        writeCsvRows(tree.items(), codes, writer);
    }

    private static void writeCsvRows(List<OrganizationNode> nodes, Map<Long, String> codes, Writer writer)
            throws IOException {
        for (OrganizationNode node : nodes) {
            String status = "normal".equals(node.effectiveStatus()) ? "正常" : "停用";
            if (OrganizationStatus.INHERIT.value().equals(node.status())) {
                status = status + "（继承上级）";
            }
            writer.write(String.join(",",
                    cell(node.name()),
                    cell(node.code()),
                    cell(status),
                    cell(Long.toString(node.memberCount())),
                    cell(node.parentId() == null ? "" : Objects.toString(codes.get(node.parentId()), "")),
                    cell(Integer.toString(node.sortOrder()))));
            writer.write('\n');
            writeCsvRows(node.children(), codes, writer);
        }
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private Predicate<OrganizationEntity> matcher(Snapshot snapshot, OrganizationFilter filter) {
        String name = normalize(filter.name());
        String code = normalize(filter.code());
        String status = filter.status() == null || filter.status().isBlank()
                ? "all"
                : filter.status().strip().toLowerCase(Locale.ROOT);
        if (!FILTER_STATUSES.contains(status)) {
            throw invalid("status must be one of all, normal, disabled, inherit");
        }
        return entity -> {
            if (name != null && !entity.getName().toLowerCase(Locale.ROOT).contains(name)) {
                return false;
            }
            if (code != null && !entity.getCode().toLowerCase(Locale.ROOT).contains(code)) {
                return false;
            }
            OrganizationStatus effective = snapshot.effective().get(entity.getId());
            return switch (status) {
                case "normal" -> effective == OrganizationStatus.NORMAL;
                case "disabled" -> effective == OrganizationStatus.DISABLED;
                case "inherit" -> ownStatus(entity) == OrganizationStatus.INHERIT;
                default -> true;
            };
        };
    }

    private OrganizationNode nodeAfterChange(long id) {
        Snapshot snapshot = snapshot();
        OrganizationEntity entity = snapshot.byId().get(id);
        if (entity == null) {
            throw new IllegalStateException("organization disappeared after the change: " + id);
        }
        return toNode(snapshot, entity, List.of());
    }

    private List<OrganizationNode> buildNodes(Snapshot snapshot, Long parentId, Set<Long> visible) {
        List<OrganizationNode> nodes = new ArrayList<>();
        for (OrganizationEntity child : snapshot.children().getOrDefault(parentId, List.of())) {
            if (!visible.contains(child.getId())) {
                continue;
            }
            List<OrganizationNode> children = buildNodes(snapshot, child.getId(), visible);
            nodes.add(toNode(snapshot, child, children));
        }
        return nodes;
    }

    private static OrganizationNode toNode(Snapshot snapshot, OrganizationEntity entity, List<OrganizationNode> children) {
        return new OrganizationNode(
                entity.getId(),
                entity.getParentId(),
                entity.getName(),
                entity.getCode(),
                ownStatus(entity).value(),
                snapshot.effective().get(entity.getId()).value(),
                snapshot.subtreeCounts().getOrDefault(entity.getId(), 0L),
                entity.getSortOrder() == null ? 0 : entity.getSortOrder(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                children);
    }

    private Snapshot snapshot() {
        List<OrganizationEntity> all = organizations.selectList(Wrappers.<OrganizationEntity>lambdaQuery()
                .orderByAsc(OrganizationEntity::getSortOrder)
                .orderByAsc(OrganizationEntity::getId));
        Map<Long, OrganizationEntity> byId = new LinkedHashMap<>();
        for (OrganizationEntity entity : all) {
            byId.put(entity.getId(), entity);
        }
        Map<Long, List<OrganizationEntity>> children = new LinkedHashMap<>();
        for (OrganizationEntity entity : all) {
            children.computeIfAbsent(entity.getParentId(), key -> new ArrayList<>()).add(entity);
        }
        Map<Long, OrganizationStatus> effective = new HashMap<>();
        for (OrganizationEntity entity : all) {
            effectiveStatus(entity, byId, effective);
        }
        Map<Long, Set<Long>> directMembers = new HashMap<>();
        for (OrganizationMemberEntity member : members.selectList(null)) {
            directMembers.computeIfAbsent(member.getOrganizationId(), key -> new HashSet<>())
                    .add(member.getAccountId());
        }
        Map<Long, Set<Long>> subtreeAccounts = new HashMap<>();
        Map<Long, Long> subtreeCounts = new HashMap<>();
        for (OrganizationEntity entity : all) {
            subtreeCounts.put(entity.getId(),
                    (long) subtreeAccounts(entity.getId(), children, directMembers, subtreeAccounts).size());
        }
        return new Snapshot(byId, children, effective, subtreeCounts);
    }

    private static OrganizationStatus effectiveStatus(
            OrganizationEntity entity, Map<Long, OrganizationEntity> byId, Map<Long, OrganizationStatus> memo) {
        OrganizationStatus cached = memo.get(entity.getId());
        if (cached != null) {
            return cached;
        }
        OrganizationStatus own = ownStatus(entity);
        OrganizationStatus resolved;
        if (own != OrganizationStatus.INHERIT) {
            resolved = own;
        } else {
            OrganizationEntity parent = entity.getParentId() == null ? null : byId.get(entity.getParentId());
            resolved = parent == null ? OrganizationStatus.NORMAL : effectiveStatus(parent, byId, memo);
        }
        memo.put(entity.getId(), resolved);
        return resolved;
    }

    private static Set<Long> subtreeAccounts(
            long id,
            Map<Long, List<OrganizationEntity>> children,
            Map<Long, Set<Long>> direct,
            Map<Long, Set<Long>> memo) {
        Set<Long> cached = memo.get(id);
        if (cached != null) {
            return cached;
        }
        Set<Long> result = new HashSet<>(direct.getOrDefault(id, Set.of()));
        for (OrganizationEntity child : children.getOrDefault(id, List.of())) {
            result.addAll(subtreeAccounts(child.getId(), children, direct, memo));
        }
        Set<Long> frozen = Set.copyOf(result);
        memo.put(id, frozen);
        return frozen;
    }

    private long subtreeSize(Snapshot snapshot, long id) {
        Set<Long> ids = new HashSet<>();
        collectSubtree(snapshot, id, ids);
        return ids.size();
    }

    private static void collectSubtree(Snapshot snapshot, long id, Set<Long> collected) {
        if (!collected.add(id)) {
            return;
        }
        for (OrganizationEntity child : snapshot.children().getOrDefault(id, List.of())) {
            collectSubtree(snapshot, child.getId(), collected);
        }
    }

    private static boolean hasSelectedAncestor(Snapshot snapshot, long id, Set<Long> selected) {
        OrganizationEntity entity = snapshot.byId().get(id);
        for (OrganizationEntity cursor = entity == null || entity.getParentId() == null
                ? null
                : snapshot.byId().get(entity.getParentId());
             cursor != null;
             cursor = cursor.getParentId() == null ? null : snapshot.byId().get(cursor.getParentId())) {
            if (selected.contains(cursor.getId())) {
                return true;
            }
        }
        return false;
    }

    private int nextSortOrder(Long parentId) {
        List<OrganizationEntity> siblings = organizations.selectList(Wrappers.<OrganizationEntity>lambdaQuery()
                .eq(parentId != null, OrganizationEntity::getParentId, parentId)
                .isNull(parentId == null, OrganizationEntity::getParentId));
        return siblings.stream()
                .map(OrganizationEntity::getSortOrder)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(-1) + 1;
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        OrganizationEntity existing = organizations.selectOne(Wrappers.<OrganizationEntity>lambdaQuery()
                .eq(OrganizationEntity::getCode, code));
        if (existing != null && !existing.getId().equals(excludeId)) {
            throw codeTaken(code);
        }
    }

    private OrganizationEntity require(long id) {
        OrganizationEntity entity = organizations.selectById(id);
        if (entity == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND", "organization not found: " + id);
        }
        return entity;
    }

    private static OrganizationStatus ownStatus(OrganizationEntity entity) {
        try {
            return OrganizationStatus.fromValue(entity.getStatus());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("organization has an unsupported status: " + entity.getId(), e);
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip().toLowerCase(Locale.ROOT);
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    private static ConflictException codeTaken(String code) {
        return new ConflictException("ORGANIZATION_CODE_TAKEN", "organization code is already taken: " + code);
    }

    private record Snapshot(
            Map<Long, OrganizationEntity> byId,
            Map<Long, List<OrganizationEntity>> children,
            Map<Long, OrganizationStatus> effective,
            Map<Long, Long> subtreeCounts) {
    }
}