package cn.tolim.brainid.mgt.tenant.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantAdminMapper;
import cn.tolim.brainid.mgt.tenant.persistence.TenantAdminMapper.TenantSummaryRow;
import cn.tolim.brainid.mgt.tenant.web.TenantMemberView;
import cn.tolim.brainid.mgt.tenant.web.TenantPageResponse;
import cn.tolim.brainid.mgt.tenant.web.TenantProfileResponse;
import cn.tolim.brainid.mgt.tenant.web.TenantSummary;

public final class TenantAdminService {

    private static final int MAX_PROFILE_ENTRIES = 40;
    private static final int MAX_PROFILE_STRING = 500;
    private static final Pattern PROFILE_KEY = Pattern.compile("[a-zA-Z][a-zA-Z0-9_.-]{0,63}");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Set<String> TENANT_STATUSES = Set.of("active", "disabled");

    private final TenantAdminMapper mapper;
    private final TenantRepository tenants;
    private final TenantMemberRepository members;
    private final LocalIdentityRepository accounts;
    private final AuditRecorder audit;

    public TenantAdminService(
            TenantAdminMapper mapper,
            TenantRepository tenants,
            TenantMemberRepository members,
            LocalIdentityRepository accounts,
            AuditRecorder audit) {
        this.mapper = mapper;
        this.tenants = tenants;
        this.members = members;
        this.accounts = accounts;
        this.audit = audit;
    }

    public TenantPageResponse list(String keyword, String status, int page, int size) {
        PageQuery query = pageQuery(page, size);
        String normalizedKeyword = text(keyword);
        if (normalizedKeyword != null && normalizedKeyword.length() > 100) {
            throw invalid("keyword must not exceed 100 characters");
        }
        String normalizedStatus = text(status);
        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toLowerCase(Locale.ROOT);
            if (!TENANT_STATUSES.contains(normalizedStatus)) {
                throw invalid("status must be active or disabled");
            }
        }
        List<TenantSummary> items = mapper
                .list(normalizedKeyword, normalizedStatus, query.size(), query.offset())
                .stream()
                .map(TenantAdminService::toSummary)
                .toList();
        return new TenantPageResponse(
                items,
                query.page(),
                query.size(),
                mapper.count(normalizedKeyword, normalizedStatus));
    }

    public TenantProfileResponse get(long tenantId) {
        Tenant tenant = requireTenant(tenantId);
        TenantProfile profile = tenants.findProfile(tenantId)
                .orElseThrow(() -> new IllegalStateException("tenant profile is missing: " + tenantId));
        return toProfile(tenant, profile);
    }

    public TenantProfileResponse create(String code, String name) {
        TenantCode tenantCode;
        try {
            tenantCode = TenantCode.of(code);
        } catch (IllegalArgumentException e) {
            throw invalid("code must be 2-64 characters of lowercase letters, digits, '_' or '-'");
        }
        String cleanName = requireName(name);
        Tenant tenant = tenants.create(tenantCode, cleanName);
        audit.record("TENANT_CREATED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenant.id()),
                Map.of("code", tenant.code().value(), "name", tenant.name()));
        return get(tenant.id());
    }

    public TenantProfileResponse update(long tenantId, String name, String status) {
        TenantStatus tenantStatus = tenantStatus(status);
        Tenant tenant = tenants.update(tenantId, requireName(name), tenantStatus);
        audit.record("TENANT_UPDATED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("code", tenant.code().value(), "status", tenant.status().databaseValue()));
        return get(tenantId);
    }

    public TenantProfileResponse updateProfile(long tenantId, Map<String, Object> branding,
                                               Map<String, Object> settings, Map<String, Object> quota) {
        requireTenant(tenantId);
        Map<String, Object> cleanBranding = validateProfile("branding", branding);
        validateBranding(cleanBranding);
        Map<String, Object> cleanSettings = validateProfile("settings", settings);
        Map<String, Object> cleanQuota = validateProfile("quota", quota);
        validateQuota(cleanQuota);
        TenantProfile profile = tenants.updateProfile(tenantId, cleanBranding, cleanSettings, cleanQuota);
        audit.record("TENANT_PROFILE_UPDATED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("code", tenants.findById(tenantId).orElseThrow().code().value()));
        return toProfile(requireTenant(tenantId), profile);
    }

    public List<TenantMemberView> members(long tenantId) {
        requireTenant(tenantId);
        return members.listByTenant(tenantId).stream()
                .map(this::toMemberView)
                .toList();
    }

    public TenantMemberView addMember(long tenantId, String loginName) {
        requireTenant(tenantId);
        LoginName name;
        try {
            name = LoginName.of(loginName);
        } catch (IllegalArgumentException e) {
            throw invalid("loginName must be a valid login name");
        }
        Account account = accounts.findAccountByLoginName(name)
                .orElseThrow(() -> new NotFoundException(
                        WebErrorCodes.INVALID_REQUEST, "account not found: " + name.value()));
        enforceMemberQuota(tenantId);
        TenantMember member = members.add(tenantId, account.id());
        audit.record("TENANT_MEMBER_ADDED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("accountId", Long.toString(account.id())));
        return toMemberView(member, account);
    }

    public void removeMember(long tenantId, long accountId) {
        requireTenant(tenantId);
        members.remove(tenantId, accountId);
        audit.record("TENANT_MEMBER_REMOVED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("accountId", Long.toString(accountId)));
    }

    private void enforceMemberQuota(long tenantId) {
        TenantProfile profile = tenants.findProfile(tenantId).orElse(null);
        if (profile == null) {
            return;
        }
        Object configured = profile.quota().get("maxMembers");
        if (!(configured instanceof Number maxMembers)) {
            return;
        }
        long limit = maxMembers.longValue();
        if (limit > 0 && members.listByTenant(tenantId).size() >= limit) {
            throw new ConflictException(
                    "TENANT_MEMBER_QUOTA_EXCEEDED",
                    "tenant member quota of " + limit + " has been reached");
        }
    }

    private TenantMemberView toMemberView(TenantMember member) {
        return accounts.findAccount(member.accountId())
                .map(account -> toMemberView(member, account))
                .orElseGet(() -> new TenantMemberView(
                        member.accountId(),
                        "#" + member.accountId(),
                        null,
                        member.status().databaseValue(),
                        member.createdAt()));
    }

    private static TenantMemberView toMemberView(TenantMember member, Account account) {
        return new TenantMemberView(
                member.accountId(),
                account.loginName(),
                account.displayName(),
                member.status().databaseValue(),
                member.createdAt());
    }

    private static TenantSummary toSummary(TenantSummaryRow row) {
        return new TenantSummary(
                row.id(),
                row.code(),
                row.name(),
                row.status(),
                row.memberCount(),
                row.orgUnitCount(),
                row.createdAt());
    }

    private static TenantProfileResponse toProfile(Tenant tenant, TenantProfile profile) {
        return new TenantProfileResponse(
                tenant.id(),
                tenant.code().value(),
                tenant.name(),
                tenant.status().databaseValue(),
                profile.branding(),
                profile.settings(),
                profile.quota(),
                profile.version(),
                tenant.createdAt(),
                profile.updatedAt());
    }

    private Tenant requireTenant(long tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new NotFoundException(
                        "TENANT_NOT_FOUND", "tenant not found: " + tenantId));
    }

    private static Map<String, Object> validateProfile(String field, Map<String, Object> value) {
        if (value == null) {
            return Map.of();
        }
        if (value.size() > MAX_PROFILE_ENTRIES) {
            throw invalid(field + " must not have more than " + MAX_PROFILE_ENTRIES + " entries");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        value.forEach((key, entry) -> {
            if (key == null || !PROFILE_KEY.matcher(key).matches()) {
                throw invalid(field + " contains an invalid key");
            }
            if (entry instanceof String text) {
                if (text.length() > MAX_PROFILE_STRING) {
                    throw invalid(field + "." + key + " must not exceed " + MAX_PROFILE_STRING + " characters");
                }
                result.put(key, text);
            } else if (entry instanceof Number || entry instanceof Boolean) {
                result.put(key, entry);
            } else {
                throw invalid(field + "." + key + " must be a string, number or boolean");
            }
        });
        return result;
    }

    private static void validateBranding(Map<String, Object> branding) {
        Object title = branding.get("title");
        if (title instanceof String text && text.length() > 80) {
            throw invalid("branding.title must not exceed 80 characters");
        }
        Object color = branding.get("primaryColor");
        if (color != null && (!(color instanceof String text) || !COLOR.matcher(text).matches())) {
            throw invalid("branding.primaryColor must be a hex color");
        }
        Object logo = branding.get("logoUrl");
        if (logo instanceof String text && !text.isEmpty()
                && !text.startsWith("http://") && !text.startsWith("https://") && !text.startsWith("/")) {
            throw invalid("branding.logoUrl must be an http(s) URL or an absolute path");
        }
    }

    private static void validateQuota(Map<String, Object> quota) {
        Object maxMembers = quota.get("maxMembers");
        if (maxMembers == null) {
            return;
        }
        if (!(maxMembers instanceof Number number)
                || number.longValue() < 1
                || number.longValue() > 1_000_000) {
            throw invalid("quota.maxMembers must be between 1 and 1000000");
        }
    }

    private static TenantStatus tenantStatus(String value) {
        String normalized = text(value);
        if (normalized == null) {
            throw invalid("status must be active or disabled");
        }
        return switch (normalized.toLowerCase(Locale.ROOT)) {
            case "active" -> TenantStatus.ACTIVE;
            case "disabled" -> TenantStatus.DISABLED;
            default -> throw invalid("status must be active or disabled");
        };
    }

    private static String requireName(String name) {
        String clean = text(name);
        if (clean == null || clean.length() > 128) {
            throw invalid("name must be 1-128 characters");
        }
        return clean;
    }

    private static PageQuery pageQuery(int page, int size) {
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > PageQuery.MAX_SIZE) {
            throw invalid("size must be between 1 and " + PageQuery.MAX_SIZE);
        }
        return new PageQuery(page, size);
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}