package cn.tolim.brainid.mgt.log.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.log.web.AuditLogItem;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupEntity;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import tools.jackson.databind.json.JsonMapper;

public class AuditLogService {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int EXPORT_LIMIT = 10_000;
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditEventRepository repository;
    private final LocalAccountProvisioning accounts;
    private final ApplicationAdminMapper applications;
    private final OrganizationMapper organizations;
    private final UserGroupMapper groups;
    private final Clock clock;

    public AuditLogService(
            AuditEventRepository repository,
            LocalAccountProvisioning accounts,
            ApplicationAdminMapper applications,
            OrganizationMapper organizations,
            UserGroupMapper groups,
            Clock clock) {
        this.repository = repository;
        this.accounts = accounts;
        this.applications = applications;
        this.organizations = organizations;
        this.groups = groups;
        this.clock = clock;
    }

    public PageResult<AuditLogItem> search(
            String category,
            String keyword,
            String outcome,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        AuditLogCategory logCategory = AuditLogCategory.of(category);
        requireValidRange(from, to);
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        AuditQuery query = query(logCategory, keyword, outcome, from, to, size, (page - 1) * size);
        List<AuditEvent> events = repository.search(query);
        long total = repository.count(query);
        return new PageResult<>(toItems(events), page, size, total);
    }

    public String exportCsv(
            String category,
            String keyword,
            String outcome,
            LocalDate from,
            LocalDate to) {
        AuditLogCategory logCategory = AuditLogCategory.of(category);
        requireValidRange(from, to);
        List<AuditLogItem> items = new ArrayList<>();
        for (int offset = 0; offset < EXPORT_LIMIT; offset += AuditQuery.MAX_LIMIT) {
            int limit = Math.min(AuditQuery.MAX_LIMIT, EXPORT_LIMIT - offset);
            List<AuditLogItem> batch = toItems(repository.search(
                    query(logCategory, keyword, outcome, from, to, limit, offset)));
            items.addAll(batch);
            if (batch.size() < limit) {
                break;
            }
        }
        StringBuilder csv = new StringBuilder(
                "occurred_at,actor_id,actor_name,event_code,target_type,target_id,target_name,outcome,ip,details\n");
        for (AuditLogItem item : items) {
            csv.append(cell(item.occurredAt() == null ? null : item.occurredAt().toString()))
                    .append(',').append(cell(item.actorId()))
                    .append(',').append(cell(item.actorName()))
                    .append(',').append(cell(item.eventCode()))
                    .append(',').append(cell(item.targetType()))
                    .append(',').append(cell(item.targetId()))
                    .append(',').append(cell(item.targetName()))
                    .append(',').append(cell(item.outcome()))
                    .append(',').append(cell(ip(item.details())))
                    .append(',').append(cell(JSON.writeValueAsString(item.details())))
                    .append('\n');
        }
        return csv.toString();
    }

    public static String ip(Map<String, Object> details) {
        Object value = details == null ? null : details.get("ip");
        return value == null ? null : value.toString();
    }

    private AuditQuery query(
            AuditLogCategory category,
            String keyword,
            String outcome,
            LocalDate from,
            LocalDate to,
            int limit,
            int offset) {
        ZoneId zone = ZoneId.systemDefault();
        Instant fromInstant = from == null ? null : from.atStartOfDay(zone).toInstant();
        Instant toInstant = to == null ? null : to.atTime(LocalTime.MAX).atZone(zone).toInstant();
        return new AuditQuery(
                null,
                null,
                parseOutcome(outcome),
                fromInstant,
                toInstant,
                limit,
                offset,
                category.eventCodes(),
                keyword);
    }

    private List<AuditLogItem> toItems(List<AuditEvent> events) {
        Map<Long, String> accountNames = new HashMap<>();
        Map<Long, String> applicationNames = new HashMap<>();
        Map<Long, String> organizationNames = new HashMap<>();
        Map<Long, String> groupNames = new HashMap<>();

        Set<Long> accountIds = new HashSet<>();
        Set<Long> applicationIds = new java.util.HashSet<>();
        Set<Long> organizationIds = new java.util.HashSet<>();
        Set<Long> groupIds = new java.util.HashSet<>();
        for (AuditEvent event : events) {
            Long actor = parseId(event.actorId());
            if (actor != null) {
                accountIds.add(actor);
            }
            Long target = parseId(event.targetId());
            if (target == null || event.targetType() == null) {
                continue;
            }
            switch (event.targetType()) {
                case "account" -> accountIds.add(target);
                case "application" -> applicationIds.add(target);
                case "organization" -> organizationIds.add(target);
                case "user_group" -> groupIds.add(target);
                default -> {
                }
            }
        }
        if (!accountIds.isEmpty()) {
            for (Account account : accounts.findAccounts(accountIds)) {
                accountNames.put(account.id(), account.displayName());
            }
        }
        if (!applicationIds.isEmpty()) {
            applications.selectBatchIds(applicationIds)
                    .forEach(entity -> applicationNames.put(entity.getId(), entity.getName()));
        }
        if (!organizationIds.isEmpty()) {
            organizations.selectBatchIds(organizationIds)
                    .forEach(entity -> organizationNames.put(entity.getId(), entity.getName()));
        }
        if (!groupIds.isEmpty()) {
            groups.selectBatchIds(groupIds)
                    .forEach(entity -> groupNames.put(entity.getId(), entity.getName()));
        }

        List<AuditLogItem> items = new ArrayList<>(events.size());
        for (AuditEvent event : events) {
            Long actor = parseId(event.actorId());
            Long target = parseId(event.targetId());
            String targetName = switch (event.targetType() == null ? "" : event.targetType()) {
                case "account" -> target == null ? null : accountNames.get(target);
                case "application" -> target == null ? null : applicationNames.get(target);
                case "organization" -> target == null ? null : organizationNames.get(target);
                case "user_group" -> target == null ? null : groupNames.get(target);
                default -> null;
            };
            items.add(new AuditLogItem(
                    event.id(),
                    event.occurredAt(),
                    event.actorId(),
                    actor == null ? null : accountNames.get(actor),
                    event.eventCode(),
                    event.targetType(),
                    event.targetId(),
                    targetName,
                    event.outcome().name(),
                    event.details()));
        }
        return items;
    }

    private static AuditOutcome parseOutcome(String outcome) {
        if (outcome == null || outcome.isBlank()) {
            return null;
        }
        try {
            return AuditOutcome.valueOf(outcome.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid("outcome must be one of success, failure");
        }
    }

    private static void requireValidRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw invalid("from must not be after to");
        }
    }

    private static Long parseId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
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

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}