package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ActionExpressionTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private final FakeActionRepository repository = new FakeActionRepository();
    private final ActionService service = new ActionService(repository,
            mock(AppsService.class), new EditionConfig("enterprise"));

    @Test
    void readsAStringUserAttribute() {
        repository.add(FakeActionRepository.claimMap("a1", null, "department",
                "user.attributes.department", true, 0));

        assertThat(claimValues()).containsEntry("department", "Engineering");
    }

    @Test
    void readsNestedMapsWithIndexSyntax() {
        repository.add(FakeActionRepository.claimMap("a1", null, "level",
                "user['attributes']['level']", true, 0));

        assertThat(claimValues()).containsEntry("level", "7");
    }

    @Test
    void readsTheApplicationAndSessionMaps() {
        repository.add(FakeActionRepository.claimMap("a1", null, "audience",
                "app.name", true, 0));
        repository.add(FakeActionRepository.claimMap("a2", null, "firstScope",
                "session.scopes[0]", true, 0));

        assertThat(claimValues()).containsEntry("audience", "Portal").containsEntry(
                "firstScope", "openid");
    }

    @Test
    void rendersNumericResultsAsText() {
        repository.add(FakeActionRepository.claimMap("a1", null, "loginMethod",
                "user.authnType", true, 0));

        assertThat(claimValues()).containsEntry("loginMethod", "2");
    }

    @Test
    void rendersBooleanResultsAsText() {
        repository.add(FakeActionRepository.claimMap("a1", null, "verified",
                "claims.email_verified", true, 0));

        assertThat(claimValues()).containsEntry("verified", "true");
    }

    @Test
    void skipsNullAndBlankResults() {
        repository.add(FakeActionRepository.claimMap("a1", null, "org", "user.orgId", true, 0));
        repository.add(FakeActionRepository.claimMap("a2", null, "note", "claims.note", true, 0));

        assertThat(claimValues()).isEmpty();
    }

    @Test
    void rejectsAReservedClaimName() {
        ActionDraft draft = new ActionDraft(null, "sub", ActionDefinition.HOOK_CLAIM_MAP,
                "user.username", null, null, true, 0);

        assertThatThrownBy(() -> service.create("inst-1", draft, "admin"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_NAME_RESERVED"));
        assertThat(repository.inserts()).isZero();
    }

    @Test
    void rejectsAnUnparsableExpression() {
        ActionDraft draft = new ActionDraft(null, "department", ActionDefinition.HOOK_CLAIM_MAP,
                "user.attributes.department.", null, null, true, 0);

        assertThatThrownBy(() -> service.create("inst-1", draft, "admin"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_EXPRESSION_INVALID"));
        assertThat(repository.inserts()).isZero();
    }

    @Test
    void rejectsAnHttpActionWithoutAnEndpoint() {
        ActionDraft draft = new ActionDraft(null, "enrich", ActionDefinition.HOOK_HTTP_PRE_TOKEN,
                null, null, SECRET, true, 0);

        assertThatThrownBy(() -> service.create("inst-1", draft, "admin"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_ENDPOINT_REQUIRED"));
        assertThat(repository.inserts()).isZero();
    }

    @Test
    void rejectsAnHttpActionWithAShortSecret() {
        ActionDraft draft = new ActionDraft(null, "enrich", ActionDefinition.HOOK_HTTP_PRE_TOKEN,
                null, "https://hooks.example.com/enrich", "short", true, 0);

        assertThatThrownBy(() -> service.create("inst-1", draft, "admin"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACTION_SECRET_INVALID"));
        assertThat(repository.inserts()).isZero();
    }

    @Test
    void createsAnHttpActionWithoutAnExpression() {
        ActionDraft draft = new ActionDraft(null, "enrich", ActionDefinition.HOOK_HTTP_PRE_TOKEN,
                null, "https://hooks.example.com/enrich", SECRET, true, 0);

        ActionDefinition created = service.create("inst-1", draft, "admin");

        assertThat(created.hookType()).isEqualTo(ActionDefinition.HOOK_HTTP_PRE_TOKEN);
        assertThat(created.endpoint()).isEqualTo("https://hooks.example.com/enrich");
        assertThat(created.hasSecret()).isTrue();
    }

    private Map<String, String> claimValues() {
        return service.claimValues("inst-1", "app-1", context());
    }

    private static ActionContext context() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.com");
        user.setMobile("13800000000");
        user.setInstId("inst-1");
        user.setAuthnType(2);
        HashMap<String, String> attributes = new HashMap<>();
        attributes.put("department", "Engineering");
        attributes.put("level", "7");
        user.setExtraAttributeMap(attributes);

        Map<String, Object> app = ActionContext.applicationAttributes("app-1", "Portal",
                "OIDC", "org-1");
        Map<String, Object> session = ActionContext.sessionAttributes("inst-1", "app-1",
                List.of("openid", "profile"));
        Map<String, Object> claims = new HashMap<>();
        claims.put("email_verified", Boolean.TRUE);
        claims.put("note", "");
        return new ActionContext(ActionContext.userAttributes(user), app, session, claims);
    }
}