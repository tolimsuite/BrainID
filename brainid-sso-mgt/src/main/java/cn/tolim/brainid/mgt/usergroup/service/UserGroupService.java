package cn.tolim.brainid.mgt.usergroup.service;

import java.io.IOException;
import java.io.Writer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.usergroup.domain.UserGroupStatus;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupEntity;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberEntity;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberMapper;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupCreateRequest;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupDeleteResult;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupDetail;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupListResponse;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupMemberView;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupNode;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupReorderRequest;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupSessionsLogoutResult;
import cn.tolim.brainid.mgt.usergroup.web.UserGroupUpdateRequest;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.dao.DuplicateKeyException;

public final class UserGroupService {

    private static final String TARGET_TYPE = "user_group";
    private static final Set<String> STATUSES = Set.of("normal", "disabled");
    private static final int DETAIL_MEMBER_LIMIT = 500;
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final UserGroupMapper groups;
    private final UserGroupMemberMapper members;
    private final LocalAccountProvisioning accounts;
    private final LoginSessions sessions;
    private final AuditRecorder audit;

    public UserGroupService(
            UserGroupMapper groups,
            UserGroupMemberMapper members,
            LocalAccountProvisioning accounts,
            LoginSessions sessions,
            AuditRecorder audit) {
        this.groups = groups;
        this.members = members;
        this.accounts = accounts;
        this.sessions = sessions;
        this.audit = audit;
    }

    public UserGroupListResponse list(UserGroupFilter filter) {
        String name = normalize(filter.name());
        String code = normalize(filter.code());
        String status = filterValue(filter.status());
        Map<Long, Long> counts = memberCounts();
        List<UserGroupNode> items = groups.selectList(Wrappers.<UserGroupEntity>lambdaQuery()
                        .orderByAsc(UserGroupEntity::getSortOrder)
                        .orderByAsc(UserGroupEntity::getId))
                .stream()
                .filter(group -> name == null || group.getName().toLowerCase(Locale.ROOT).contains(name))
                .filter(group -> code == null || group.getCode().toLowerCase(Locale.ROOT).contains(code))
                .filter(group -> status == null || status.equals(group.getStatus()))
                .map(group -> toNode(group, counts.getOrDefault(group.getId(), 0L)))
                .toList();
        return new UserGroupListResponse(items.size(), items);
    }

    public UserGroupDetail detail(long id) {
        UserGroupEntity group = require(id);
        long count = memberCounts().getOrDefault(id, 0L);
        List<UserGroupMemberEntity> rows = members.selectList(Wrappers
                .<UserGroupMemberEntity>lambdaQuery()
                .eq(UserGroupMemberEntity::getGroupId, id));
        List<Long> accountIds = rows.stream().map(UserGroupMemberEntity::getAccountId).toList();
        List<UserGroupMemberView> members = accounts.findAccounts(accountIds).stream()
                .sorted(Comparator.comparing(Account::loginName))
                .limit(DETAIL_MEMBER_LIMIT)
                .map(account -> new UserGroupMemberView(
                        account.id(), account.loginName(), account.displayName()))
                .toList();
        return new UserGroupDetail(
                group.getId(),
                group.getName(),
                group.getCode(),
                group.getStatus(),
                count,
                group.getSortOrder() == null ? 0 : group.getSortOrder(),
                group.getCreatedAt(),
                group.getUpdatedAt(),
                members);
    }

    public UserGroupNode create(UserGroupCreateRequest request) {
        String name = request.name().strip();
        String code = request.code().strip();
        UserGroupStatus status = request.status() == null
                ? UserGroupStatus.NORMAL
                : UserGroupStatus.fromValue(request.status());
        ensureCodeAvailable(code, null);
        UserGroupEntity entity = new UserGroupEntity();
        entity.setName(name);
        entity.setCode(code);
        entity.setStatus(status.value());
        entity.setSortOrder(nextSortOrder());
        try {
            groups.insert(entity);
        } catch (DuplicateKeyException e) {
            throw codeTaken(code);
        }
        audit.record("USER_GROUP_CREATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(entity.getId()), Map.of("code", code, "status", status.value()));
        return toNode(entity, 0L);
    }

    public UserGroupNode update(long id, UserGroupUpdateRequest request) {
        UserGroupEntity entity = require(id);
        String code = request.code().strip();
        ensureCodeAvailable(code, id);
        entity.setName(request.name().strip());
        entity.setCode(code);
        if (request.status() != null) {
            entity.setStatus(UserGroupStatus.fromValue(request.status()).value());
        }
        try {
            groups.updateById(entity);
        } catch (DuplicateKeyException e) {
            throw codeTaken(code);
        }
        audit.record("USER_GROUP_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id),
                Map.of("code", code, "status", entity.getStatus()));
        return toNode(entity, memberCounts().getOrDefault(id, 0L));
    }

    public UserGroupDeleteResult delete(List<Long> ids) {
        long deleted = 0;
        for (Long id : ids.stream().distinct().toList()) {
            deleted += groups.deleteById(id);
        }
        audit.record("USER_GROUP_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "deleted", deleted));
        return new UserGroupDeleteResult(deleted);
    }

    public void reorder(UserGroupReorderRequest request) {
        List<Long> orderedIds = request.orderedIds();
        if (orderedIds.stream().distinct().count() != orderedIds.size()) {
            throw invalid("orderedIds must not contain duplicates");
        }
        List<UserGroupEntity> found = groups.selectBatchIds(orderedIds);
        if (found.size() != orderedIds.size()) {
            throw invalid("orderedIds must reference existing groups");
        }
        for (int index = 0; index < orderedIds.size(); index++) {
            UserGroupEntity update = new UserGroupEntity();
            update.setId(orderedIds.get(index));
            update.setSortOrder(index);
            groups.updateById(update);
        }
        audit.record("USER_GROUP_REORDERED", AuditOutcome.SUCCESS, TARGET_TYPE, "groups",
                Map.of("groups", orderedIds.size()));
    }

    public UserGroupSessionsLogoutResult logoutSessions(List<Long> ids) {
        List<Long> groupIds = ids.stream().distinct().toList();
        if (groupIds.isEmpty()) {
            return new UserGroupSessionsLogoutResult(0);
        }
        List<UserGroupMemberEntity> rows = members.selectList(Wrappers
                .<UserGroupMemberEntity>lambdaQuery()
                .in(UserGroupMemberEntity::getGroupId, groupIds));
        Set<Long> accountIds = rows.stream()
                .map(UserGroupMemberEntity::getAccountId)
                .collect(Collectors.toSet());
        for (Long accountId : accountIds) {
            sessions.logoutAll(Long.toString(accountId));
        }
        audit.record("USER_GROUP_SESSIONS_LOGGED_OUT", AuditOutcome.SUCCESS, TARGET_TYPE,
                groupIds.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("groups", (long) groupIds.size(), "accounts", accountIds.size()));
        return new UserGroupSessionsLogoutResult(accountIds.size());
    }

    public void writeCsv(UserGroupFilter filter, Writer writer) throws IOException {
        UserGroupListResponse list = list(filter);
        writer.write("组名称,组编码,状态,用户数,创建时间,排序\n");
        for (UserGroupNode group : list.items()) {
            writer.write(String.join(",",
                    cell(group.name()),
                    cell(group.code()),
                    cell("normal".equals(group.status()) ? "正常" : "停用"),
                    cell(Long.toString(group.memberCount())),
                    cell(group.createdAt() == null ? "" : CSV_TIME.format(group.createdAt())),
                    cell(Integer.toString(group.sortOrder()))));
            writer.write('\n');
        }
    }

    private Map<Long, Long> memberCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (UserGroupMemberEntity member : members.selectList(null)) {
            counts.merge(member.getGroupId(), 1L, Long::sum);
        }
        return counts;
    }

    private static UserGroupNode toNode(UserGroupEntity entity, long memberCount) {
        return new UserGroupNode(
                entity.getId(),
                entity.getName(),
                entity.getCode(),
                entity.getStatus(),
                memberCount,
                entity.getSortOrder() == null ? 0 : entity.getSortOrder(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private int nextSortOrder() {
        return groups.selectList(null).stream()
                .map(UserGroupEntity::getSortOrder)
                .filter(order -> order != null)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(-1) + 1;
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        UserGroupEntity existing = groups.selectOne(Wrappers.<UserGroupEntity>lambdaQuery()
                .eq(UserGroupEntity::getCode, code));
        if (existing != null && !existing.getId().equals(excludeId)) {
            throw codeTaken(code);
        }
    }

    private UserGroupEntity require(long id) {
        UserGroupEntity entity = groups.selectById(id);
        if (entity == null) {
            throw new NotFoundException("USER_GROUP_NOT_FOUND", "user group not found: " + id);
        }
        return entity;
    }

    private static String filterValue(String raw) {
        if (raw == null || raw.isBlank() || "all".equalsIgnoreCase(raw.strip())) {
            return null;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw invalid("status must be one of all, normal, disabled");
        }
        return normalized;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip().toLowerCase(Locale.ROOT);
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

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    private static ConflictException codeTaken(String code) {
        return new ConflictException("USER_GROUP_CODE_TAKEN", "user group code is already taken: " + code);
    }
}