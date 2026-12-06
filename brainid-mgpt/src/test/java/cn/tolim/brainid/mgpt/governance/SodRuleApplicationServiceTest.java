package cn.tolim.brainid.mgpt.governance;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleHolder;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleQuery;
import cn.tolim.brainid.communal.data.governance.SodRule;
import cn.tolim.brainid.communal.data.governance.SodRuleRepository;
import cn.tolim.brainid.communal.data.governance.SodSeverity;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SodRuleApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T00:00:00Z");

    private SodRuleRepository sodRuleRepository;
    private EffectiveRoleQuery effectiveRoleQuery;
    private RolesService rolesService;
    private HistorySystemLogsService systemLogsService;
    private SodRuleApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        sodRuleRepository = mock(SodRuleRepository.class);
        effectiveRoleQuery = mock(EffectiveRoleQuery.class);
        rolesService = mock(RolesService.class);
        systemLogsService = mock(HistorySystemLogsService.class);
        service = new SodRuleApplicationService(sodRuleRepository, effectiveRoleQuery,
                rolesService, systemLogsService, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createStoresANormalizedRuleForTheCurrentTenant() {
        when(rolesService.get("role-a", "inst-1")).thenReturn(role("role-a"));
        when(rolesService.get("role-b", "inst-1")).thenReturn(role("role-b"));
        when(sodRuleRepository.insert(any(SodRule.class))).thenAnswer(invocation -> {
            SodRule rule = invocation.getArgument(0);
            return new SodRule("rule-1", rule.instId(), rule.name(), rule.roleA(), rule.roleB(),
                    rule.severity(), rule.status(), rule.createdBy(), rule.createdDate());
        });

        GovernanceViews.SodRuleView created = service.create(
                new GovernanceViews.SodRuleRequest(" Duty split ", "role-a", "role-b", "high",
                        null), currentUser);

        ArgumentCaptor<SodRule> stored = ArgumentCaptor.forClass(SodRule.class);
        verify(sodRuleRepository).insert(stored.capture());
        assertThat(stored.getValue().instId()).isEqualTo("inst-1");
        assertThat(stored.getValue().name()).isEqualTo("Duty split");
        assertThat(stored.getValue().severity()).isEqualTo(SodSeverity.HIGH);
        assertThat(stored.getValue().status()).isEqualTo(SodRule.ENABLED);
        assertThat(stored.getValue().createdBy()).isEqualTo("admin-1");
        assertThat(stored.getValue().createdDate()).isEqualTo(NOW);
        assertThat(created.id()).isEqualTo("rule-1");
        verify(systemLogsService).insert(eq("sod_rule"), eq("SoD rule Duty split"),
                eq("create"), eq("success"), eq(currentUser), any(SodRule.class));
    }

    @Test
    void createRejectsARuleCombiningTheSameRoleTwice() {
        assertThatThrownBy(() -> service.create(new GovernanceViews.SodRuleRequest(
                "Self split", "role-a", "role-a", "HIGH", 1), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SOD_RULE_ROLES_IDENTICAL"));
        verifyNoInteractions(sodRuleRepository);
    }

    @Test
    void createRejectsARoleOutsideTheTenant() {
        when(rolesService.get("role-a", "inst-1")).thenReturn(role("role-a"));

        assertThatThrownBy(() -> service.create(new GovernanceViews.SodRuleRequest(
                "Duty split", "role-a", "role-foreign", "HIGH", 1), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ROLE_NOT_FOUND"));
        verifyNoInteractions(sodRuleRepository);
    }

    @Test
    void createRejectsAnUnknownSeverity() {
        when(rolesService.get("role-a", "inst-1")).thenReturn(role("role-a"));
        when(rolesService.get("role-b", "inst-1")).thenReturn(role("role-b"));

        assertThatThrownBy(() -> service.create(new GovernanceViews.SodRuleRequest(
                "Duty split", "role-a", "role-b", "EXTREME", 1), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SOD_RULE_SEVERITY_INVALID"));
        verifyNoInteractions(sodRuleRepository);
    }

    @Test
    void updateKeepsTheCreationAuditFields() {
        SodRule existing = new SodRule("rule-1", "inst-1", "Old split", "role-a", "role-b",
                SodSeverity.LOW, 0, "creator", Instant.parse("2026-01-01T00:00:00Z"));
        when(sodRuleRepository.find("inst-1", "rule-1")).thenReturn(existing);
        when(rolesService.get("role-a", "inst-1")).thenReturn(role("role-a"));
        when(rolesService.get("role-b", "inst-1")).thenReturn(role("role-b"));
        when(sodRuleRepository.update(any(SodRule.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GovernanceViews.SodRuleView updated = service.update("rule-1",
                new GovernanceViews.SodRuleRequest("New split", "role-a", "role-b", "CRITICAL",
                        null), currentUser);

        ArgumentCaptor<SodRule> stored = ArgumentCaptor.forClass(SodRule.class);
        verify(sodRuleRepository).update(stored.capture());
        assertThat(stored.getValue().name()).isEqualTo("New split");
        assertThat(stored.getValue().severity()).isEqualTo(SodSeverity.CRITICAL);
        assertThat(stored.getValue().status()).isZero();
        assertThat(stored.getValue().createdBy()).isEqualTo("creator");
        assertThat(stored.getValue().createdDate())
                .isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(updated.severity()).isEqualTo("CRITICAL");
    }

    @Test
    void deleteRejectsAnUnknownRule() {
        when(sodRuleRepository.find("inst-1", "missing")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("missing", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SOD_RULE_NOT_FOUND"));
        verify(sodRuleRepository, never()).delete(any(), any());
    }

    @Test
    void rulesPageThroughTheCurrentTenant() {
        when(sodRuleRepository.count("inst-1")).thenReturn(2L);
        when(sodRuleRepository.page("inst-1", 0, 20)).thenReturn(List.of(
                new SodRule("rule-1", "inst-1", "Split A", "role-a", "role-b",
                        SodSeverity.HIGH, 1, "admin-1", NOW),
                new SodRule("rule-2", "inst-1", "Split B", "role-c", "role-d",
                        SodSeverity.LOW, 0, "admin-1", NOW)));

        PageResult<GovernanceViews.SodRuleView> page = service.rules(null, null, currentUser);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.records()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).extracting(GovernanceViews.SodRuleView::id)
                .containsExactly("rule-1", "rule-2");
    }

    @Test
    void violationsCombineEnabledRulesWithEffectiveRoleHolders() {
        SodRule paymentsAudit = new SodRule("rule-1", "inst-1", "Payments versus audit",
                "role-pay", "role-audit", SodSeverity.HIGH, 1, "admin-1", NOW);
        SodRule paymentsReport = new SodRule("rule-2", "inst-1", "Payments versus reporting",
                "role-pay", "role-report", SodSeverity.MEDIUM, 1, "admin-1", NOW);
        when(sodRuleRepository.enabled("inst-1")).thenReturn(List.of(paymentsAudit,
                paymentsReport));
        when(effectiveRoleQuery.holders("inst-1")).thenReturn(List.of(
                new EffectiveRoleHolder("user-1", "sara", "Sara",
                        Set.of("role-pay", "role-audit", "role-report")),
                new EffectiveRoleHolder("user-2", "bob", "Bob", Set.of("role-pay"))));

        PageResult<GovernanceViews.SodViolationView> firstPage =
                service.violations(1, 1, currentUser);
        PageResult<GovernanceViews.SodViolationView> secondPage =
                service.violations(2, 1, currentUser);

        assertThat(firstPage.records()).isEqualTo(2);
        assertThat(firstPage.total()).isEqualTo(2);
        assertThat(firstPage.rows()).extracting(GovernanceViews.SodViolationView::ruleId)
                .containsExactly("rule-1");
        assertThat(secondPage.rows()).extracting(GovernanceViews.SodViolationView::ruleId)
                .containsExactly("rule-2");
        verify(effectiveRoleQuery, times(2)).holders("inst-1");
    }

    private static Roles role(String id) {
        Roles role = new Roles();
        role.setId(id);
        return role;
    }
}