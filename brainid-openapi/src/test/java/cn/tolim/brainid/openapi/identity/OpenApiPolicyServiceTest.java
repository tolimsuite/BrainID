package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpenApiPolicyServiceTest {

    private final PolicyEngine policyEngine = mock(PolicyEngine.class);
    private final OpenApiPolicyService service = new OpenApiPolicyService(policyEngine);

    @Test
    void pagesRulesWithinTheStoredList() {
        when(policyEngine.rules(anyString(), anyString())).thenReturn(List.of(
                rule("p1"), rule("p2"), rule("p3")));

        OpenApiPage<PolicyRuleView> page = service.list("inst-1", "p", 2, 2);

        assertThat(page.items()).extracting(PolicyRuleView::id).containsExactly("p3");
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void returnsAnEmptyWindowForPagesBeyondTheStoredRules() {
        when(policyEngine.rules(anyString(), anyString())).thenReturn(List.of(rule("p1")));

        OpenApiPage<PolicyRuleView> page = service.list("inst-1", "p", OpenApiPage.MAX_PAGE, 20);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void rejectsPagesAboveTheSupportedMaximum() {
        assertThatThrownBy(() -> service.list("inst-1", "p", OpenApiPage.MAX_PAGE + 1, 20))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PAGE_OUT_OF_RANGE"));
    }

    private static PolicyRule rule(String id) {
        return new PolicyRule(id, "inst-1", "p", "alice", "docs", "report", "read", "allow",
                null, null, "tester", null);
    }
}