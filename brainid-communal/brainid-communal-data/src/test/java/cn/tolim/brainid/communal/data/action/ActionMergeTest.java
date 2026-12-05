package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ActionMergeTest {

    private final FakeActionRepository repository = new FakeActionRepository();
    private final ActionService service = new ActionService(repository,
            mock(AppsService.class), new EditionConfig("enterprise"));

    @Test
    void appSpecificActionOverridesGlobalActionWithTheSameName() {
        repository.add(FakeActionRepository.claimMap("global", null, "department",
                "'global'", true, 1));
        repository.add(FakeActionRepository.claimMap("app", "app-1", "department",
                "'application'", true, 2));

        assertThat(claimValues()).containsEntry("department", "application");
    }

    @Test
    void disabledActionsAreSkipped() {
        repository.add(FakeActionRepository.claimMap("disabled", null, "department",
                "'global'", false, 1));

        assertThat(claimValues()).isEmpty();
    }

    @Test
    void appliesGlobalAndAppSpecificActionsInSortIndexOrder() {
        repository.add(FakeActionRepository.claimMap("late", null, "late", "'late'", true, 2));
        repository.add(FakeActionRepository.claimMap("early", null, "early", "'early'", true, 1));
        repository.add(FakeActionRepository.claimMap("scoped", "app-1", "scoped", "'scoped'",
                true, 0));

        assertThat(claimValues().keySet()).containsExactly("scoped", "early", "late");
    }

    @Test
    void ignoresActionsOfOtherApplications() {
        repository.add(FakeActionRepository.claimMap("other", "app-2", "department",
                "'other'", true, 0));

        assertThat(claimValues()).isEmpty();
    }

    @Test
    void neverOverridesAClaimThatIsAlreadyPresent() {
        repository.add(FakeActionRepository.claimMap("a1", null, "institution",
                "'attacker'", true, 0));

        assertThat(claimValues()).isEmpty();
    }

    private Map<String, String> claimValues() {
        return service.claimValues("inst-1", "app-1", context());
    }

    private static ActionContext context() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        Map<String, Object> claims = new HashMap<>();
        claims.put("institution", "inst-1");
        return new ActionContext(
                ActionContext.userAttributes(user),
                ActionContext.applicationAttributes("app-1", "Portal", "OIDC", "org-1"),
                ActionContext.sessionAttributes("inst-1", "app-1", List.of("openid")),
                claims);
    }
}