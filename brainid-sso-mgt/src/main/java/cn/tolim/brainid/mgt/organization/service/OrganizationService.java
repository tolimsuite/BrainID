package cn.tolim.brainid.mgt.organization.service;

import java.io.IOException;
import java.io.Writer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
        OrganizationSnapshot snapshot = loadSnapshot();
        Predicate<OrganizationEntity> matcher = OrganizationFilters.matcher(snapshot, filter);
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
                cursor = snapshot.parent(cursor);
            }
        }
        List<OrganizationNode> items = snapshot.tree(visible);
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
        return loadSnapshot().node(entity.getId());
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
        return loadSnapshot().node(id);
    }

    public OrganizationDeleteResult delete(long id) {
        require(id);
        long removed = loadSnapshot().subtreeSize(id);
        organizations.deleteById(id);
        audit.record("ORGANIZATION_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id),
                Map.of("organizations", removed));
        return new OrganizationDeleteResult(removed);
    }

    public OrganizationDeleteResult batchDelete(List<Long> ids) {
        OrganizationSnapshot snapshot = loadSnapshot();
        Set<Long> selected = Set.copyOf(ids);
        List<Long> roots = ids.stream()
                .distinct()
                .filter(snapshot::contains)
                .filter(id -> !snapshot.hasSelectedAncestor(id, selected))
                .toList();
        long removed = roots.stream().mapToLong(snapshot::subtreeSize).sum();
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
        OrganizationSnapshot snapshot = loadSnapshot();
        Set<Long> subtree = new HashSet<>();
        for (Long id : ids) {
            if (snapshot.contains(id)) {
                snapshot.collectSubtree(id, subtree);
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
        for (OrganizationEntity entity : loadSnapshot().byId().values()) {
            codes.put(entity.getId(), entity.getCode());
        }
        OrganizationCsvExporter.write(tree, codes, writer);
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

    private OrganizationSnapshot loadSnapshot() {
        return OrganizationSnapshot.load(organizations, members);
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    private static ConflictException codeTaken(String code) {
        return new ConflictException("ORGANIZATION_CODE_TAKEN", "organization code is already taken: " + code);
    }
}