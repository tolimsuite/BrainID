package cn.tolim.brainid.mgt.organization.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.mgt.organization.domain.OrganizationStatus;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberMapper;
import cn.tolim.brainid.mgt.organization.web.OrganizationNode;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

final class OrganizationSnapshot {

    private final Map<Long, OrganizationEntity> byId;
    private final Map<Long, List<OrganizationEntity>> children;
    private final Map<Long, OrganizationStatus> effective;
    private final Map<Long, Long> subtreeCounts;

    private OrganizationSnapshot(
            Map<Long, OrganizationEntity> byId,
            Map<Long, List<OrganizationEntity>> children,
            Map<Long, OrganizationStatus> effective,
            Map<Long, Long> subtreeCounts) {
        this.byId = byId;
        this.children = children;
        this.effective = effective;
        this.subtreeCounts = subtreeCounts;
    }

    static OrganizationSnapshot load(
            OrganizationMapper organizations, OrganizationMemberMapper members) {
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
        return new OrganizationSnapshot(byId, children, effective, subtreeCounts);
    }

    Map<Long, OrganizationEntity> byId() {
        return byId;
    }

    boolean contains(long id) {
        return byId.containsKey(id);
    }

    OrganizationEntity parent(OrganizationEntity entity) {
        return entity.getParentId() == null ? null : byId.get(entity.getParentId());
    }

    OrganizationStatus effective(long id) {
        return effective.get(id);
    }

    List<OrganizationNode> tree(Set<Long> visible) {
        return nodes(null, visible);
    }

    OrganizationNode node(long id) {
        OrganizationEntity entity = byId.get(id);
        if (entity == null) {
            throw new IllegalStateException("organization disappeared after the change: " + id);
        }
        return toNode(entity, List.of());
    }

    long subtreeSize(long id) {
        Set<Long> ids = new HashSet<>();
        collectSubtree(id, ids);
        return ids.size();
    }

    void collectSubtree(long id, Set<Long> collected) {
        if (!collected.add(id)) {
            return;
        }
        for (OrganizationEntity child : children.getOrDefault(id, List.of())) {
            collectSubtree(child.getId(), collected);
        }
    }

    boolean hasSelectedAncestor(long id, Set<Long> selected) {
        OrganizationEntity entity = byId.get(id);
        for (OrganizationEntity cursor = entity == null || entity.getParentId() == null
                ? null
                : byId.get(entity.getParentId());
             cursor != null;
             cursor = cursor.getParentId() == null ? null : byId.get(cursor.getParentId())) {
            if (selected.contains(cursor.getId())) {
                return true;
            }
        }
        return false;
    }

    private List<OrganizationNode> nodes(Long parentId, Set<Long> visible) {
        List<OrganizationNode> result = new ArrayList<>();
        for (OrganizationEntity child : children.getOrDefault(parentId, List.of())) {
            if (!visible.contains(child.getId())) {
                continue;
            }
            result.add(toNode(child, nodes(child.getId(), visible)));
        }
        return result;
    }

    private OrganizationNode toNode(OrganizationEntity entity, List<OrganizationNode> nodeChildren) {
        return new OrganizationNode(
                entity.getId(),
                entity.getParentId(),
                entity.getName(),
                entity.getCode(),
                ownStatus(entity).value(),
                effective.get(entity.getId()).value(),
                subtreeCounts.getOrDefault(entity.getId(), 0L),
                entity.getSortOrder() == null ? 0 : entity.getSortOrder(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                nodeChildren);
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

    static OrganizationStatus ownStatus(OrganizationEntity entity) {
        try {
            return OrganizationStatus.fromValue(entity.getStatus());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("organization has an unsupported status: " + entity.getId(), e);
        }
    }
}