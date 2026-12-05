package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class EditionGatingTest {

    private final FakeActionRepository repository = new FakeActionRepository();
    private final ActionService communityService = new ActionService(repository,
            mock(AppsService.class), new EditionConfig("community"));

    @Test
    void rejectsCreatingAnActionOutsideTheEnterpriseEdition() {
        ActionDraft draft = new ActionDraft(null, "department", ActionDefinition.HOOK_CLAIM_MAP,
                "user.attributes.department", null, null, true, 0);

        assertThatThrownBy(() -> communityService.create("inst-1", draft, "admin"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EDITION_NOT_LICENSED"));
        assertThat(repository.inserts()).isZero();
    }

    @Test
    void rejectsUpdatingAnActionOutsideTheEnterpriseEdition() {
        repository.add(FakeActionRepository.claimMap("a1", null, "department",
                "user.attributes.department", true, 0));
        ActionDraft draft = new ActionDraft(null, "department", ActionDefinition.HOOK_CLAIM_MAP,
                "'changed'", null, null, true, 0);

        assertThatThrownBy(() -> communityService.update("inst-1", "a1", draft))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EDITION_NOT_LICENSED"));
        assertThat(repository.findById("inst-1", "a1").expression())
                .isEqualTo("user.attributes.department");
    }

    @Test
    void stopsApplyingStoredActionsOutsideTheEnterpriseEdition() {
        repository.add(FakeActionRepository.claimMap("a1", null, "department",
                "user.attributes.department", true, 0));

        assertThat(communityService.claimValues("inst-1", "app-1", context())).isEmpty();
    }

    @Test
    void stopsRunningHttpHooksOutsideTheEnterpriseEdition() {
        repository.add(FakeActionRepository.httpPreToken("h1", null, "enrich",
                "https://hooks.example.com/enrich", "0123456789abcdef0123456789abcdef", true, 0));
        RecordingActionHttpTransport transport = new RecordingActionHttpTransport();
        transport.respondWith(new ActionHttpResult(200, "{\"department\":\"Engineering\"}"));
        ActionHttpHookService hooks = new ActionHttpHookService(communityService, transport,
                Clock.fixed(Instant.parse("2026-02-03T04:05:06Z"), ZoneOffset.UTC), true, false);

        assertThat(hooks.preTokenClaims("inst-1", "app-1", ActionHttpPayloadTest.payload()))
                .isEmpty();
        assertThat(transport.requests()).isEmpty();
    }

    private static ActionContext context() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        HashMap<String, String> attributes = new HashMap<>();
        attributes.put("department", "Engineering");
        user.setExtraAttributeMap(attributes);
        Map<String, Object> claims = new HashMap<>();
        return new ActionContext(
                ActionContext.userAttributes(user),
                ActionContext.applicationAttributes("app-1", "Portal", "OIDC", "org-1"),
                ActionContext.sessionAttributes("inst-1", "app-1", List.of("openid")),
                claims);
    }
}