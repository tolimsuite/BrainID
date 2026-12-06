package cn.tolim.brainid.mgpt.governance;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleHolder;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleQuery;
import cn.tolim.brainid.communal.data.governance.SodRule;
import cn.tolim.brainid.communal.data.governance.SodRuleRepository;
import cn.tolim.brainid.communal.data.governance.SodSeverity;
import cn.tolim.brainid.communal.data.governance.SodViolation;
import cn.tolim.brainid.communal.data.governance.SodViolationDetector;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

@Service
public class SodRuleApplicationService {

    private static final String TOPIC = "sod_rule";

    private final SodRuleRepository sodRuleRepository;
    private final EffectiveRoleQuery effectiveRoleQuery;
    private final RolesService rolesService;
    private final HistorySystemLogsService systemLogsService;
    private final Clock clock;

    public SodRuleApplicationService(SodRuleRepository sodRuleRepository,
                                     EffectiveRoleQuery effectiveRoleQuery,
                                     RolesService rolesService,
                                     HistorySystemLogsService systemLogsService,
                                     Clock clock) {
        this.sodRuleRepository = sodRuleRepository;
        this.effectiveRoleQuery = effectiveRoleQuery;
        this.rolesService = rolesService;
        this.systemLogsService = systemLogsService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<GovernanceViews.SodRuleView> rules(Integer page, Integer size,
                                                         UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long records = sodRuleRepository.count(currentUser.getInstId());
        List<GovernanceViews.SodRuleView> rows = sodRuleRepository
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(SodRuleApplicationService::view)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional(readOnly = true)
    public GovernanceViews.SodRuleView rule(String id, UserInfo currentUser) {
        return view(requireRule(id, currentUser));
    }

    @Transactional
    public GovernanceViews.SodRuleView create(GovernanceViews.SodRuleRequest request,
                                              UserInfo currentUser) {
        SodSeverity severity = severity(request.severity());
        requireRolePair(request.roleA(), request.roleB(), currentUser);
        SodRule rule = new SodRule(null, currentUser.getInstId(), request.name().trim(),
                request.roleA(), request.roleB(), severity,
                status(request.status(), SodRule.ENABLED), currentUser.getId(),
                clock.instant());
        SodRule stored = sodRuleRepository.insert(rule);
        audit(ConstsAct.CREATE, "SoD rule " + stored.name(), stored, currentUser);
        return view(stored);
    }

    @Transactional
    public GovernanceViews.SodRuleView update(String id, GovernanceViews.SodRuleRequest request,
                                              UserInfo currentUser) {
        SodRule existing = requireRule(id, currentUser);
        SodSeverity severity = severity(request.severity());
        requireRolePair(request.roleA(), request.roleB(), currentUser);
        SodRule updated = sodRuleRepository.update(new SodRule(existing.id(), existing.instId(),
                request.name().trim(), request.roleA(), request.roleB(), severity,
                status(request.status(), existing.status()), existing.createdBy(),
                existing.createdDate()));
        audit(ConstsAct.UPDATE, "SoD rule " + updated.name(), updated, currentUser);
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        SodRule existing = requireRule(id, currentUser);
        if (!sodRuleRepository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("SOD_RULE_NOT_FOUND", "SoD rule was not found: " + id);
        }
        audit(ConstsAct.DELETE, "SoD rule " + existing.name(), existing, currentUser);
    }

    @Transactional(readOnly = true)
    public PageResult<GovernanceViews.SodViolationView> violations(Integer page, Integer size,
                                                                   UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<SodRule> rules = sodRuleRepository.enabled(currentUser.getInstId());
        List<EffectiveRoleHolder> holders = effectiveRoleQuery.holders(currentUser.getInstId());
        List<SodViolation> violations = SodViolationDetector.detect(rules, holders);
        long records = violations.size();
        List<GovernanceViews.SodViolationView> rows = violations.stream()
                .skip(window.offset())
                .limit(window.size())
                .map(SodRuleApplicationService::violationView)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    private SodRule requireRule(String id, UserInfo currentUser) {
        SodRule rule = sodRuleRepository.find(currentUser.getInstId(), id);
        if (rule == null) {
            throw new NotFoundException("SOD_RULE_NOT_FOUND", "SoD rule was not found: " + id);
        }
        return rule;
    }

    private void requireRolePair(String roleA, String roleB, UserInfo currentUser) {
        if (roleA.equals(roleB)) {
            throw new ValidationException("SOD_RULE_ROLES_IDENTICAL",
                    "A SoD rule must combine two different roles: " + roleA);
        }
        requireRole(roleA, currentUser);
        requireRole(roleB, currentUser);
    }

    private void requireRole(String roleId, UserInfo currentUser) {
        if (rolesService.get(roleId, currentUser.getInstId()) == null) {
            throw new NotFoundException("ROLE_NOT_FOUND", "Role was not found: " + roleId);
        }
    }

    private static SodSeverity severity(String value) {
        try {
            return SodSeverity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SOD_RULE_SEVERITY_INVALID",
                    "SoD severity must be LOW, MEDIUM, HIGH or CRITICAL but was " + value,
                    exception);
        }
    }

    private static int status(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private void audit(String action, String message, SodRule rule, UserInfo currentUser) {
        systemLogsService.insert(TOPIC, message, action, ConstsActResult.SUCCESS, currentUser, rule);
    }

    private static GovernanceViews.SodRuleView view(SodRule rule) {
        return new GovernanceViews.SodRuleView(rule.id(), rule.name(), rule.roleA(), rule.roleB(),
                rule.severity().name(), rule.status(), rule.createdBy(), rule.createdDate());
    }

    private static GovernanceViews.SodViolationView violationView(SodViolation violation) {
        return new GovernanceViews.SodViolationView(violation.ruleId(), violation.ruleName(),
                violation.severity().name(), violation.userId(), violation.username(),
                violation.displayName(), violation.roleA(), violation.roleB());
    }
}