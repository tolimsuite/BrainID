package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.expression.ExpressionException;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.DataBindingPropertyAccessor;
import org.springframework.expression.spel.support.MapAccessor;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ActionService {

    private static final SpelExpressionParser PARSER = new SpelExpressionParser();

    private static final Set<String> SUPPORTED_HOOK_TYPES = Set.of(ActionDefinition.HOOK_CLAIM_MAP,
            ActionDefinition.HOOK_HTTP_PRE_TOKEN);

    private static final Set<String> RESERVED_CLAIM_NAMES = Set.of(
            "sub", "iss", "aud", "exp", "iat", "auth_time", "nonce", "acr", "amr",
            "azp", "sid", "jti", "client_id", "scope");

    private static final int MIN_SECRET_LENGTH = 16;

    private final ActionRepository actionRepository;

    private final AppsService appsService;

    private final EditionConfig editionConfig;

    private final Cache<String, List<ActionDefinition>> claimActionCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(30))
            .maximumSize(1000)
            .build();

    private final Cache<String, List<ActionDefinition>> preTokenActionCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(30))
            .maximumSize(1000)
            .build();

    public ActionService(ActionRepository actionRepository, AppsService appsService,
                         EditionConfig editionConfig) {
        this.actionRepository = actionRepository;
        this.appsService = appsService;
        this.editionConfig = editionConfig;
    }

    public List<ActionDefinition> actions(String instId, String appId, String hookType,
                                          Boolean enabled) {
        String normalizedHookType = blankToNull(hookType);
        return actionRepository.findAll(instId, blankToNull(appId),
                normalizedHookType == null ? null : normalizedHookType.toUpperCase(Locale.ROOT),
                enabled);
    }

    public ActionDefinition create(String instId, ActionDraft draft, String createdBy) {
        editionConfig.requireEnterprise("Actions");
        ActionDefinition created = actionRepository.insert(instId, validate(instId, draft, true),
                createdBy);
        invalidate(instId);
        return created;
    }

    public ActionDefinition update(String instId, String id, ActionDraft draft) {
        editionConfig.requireEnterprise("Actions");
        ActionDefinition updated = actionRepository.update(instId, id,
                validate(instId, draft, false));
        if (updated == null) {
            throw new NotFoundException("ACTION_NOT_FOUND", "Action was not found: " + id);
        }
        invalidate(instId);
        return updated;
    }

    // Deleting stays available outside the enterprise edition so stored actions can be removed.
    public void delete(String instId, String id) {
        if (!actionRepository.delete(instId, id)) {
            throw new NotFoundException("ACTION_NOT_FOUND", "Action was not found: " + id);
        }
        invalidate(instId);
    }

    public Map<String, String> claimValues(String instId, String appId, ActionContext context) {
        if (!editionConfig.isEnterprise()) {
            return Map.of();
        }
        List<ActionDefinition> definitions = claimActions(instId);
        if (definitions.isEmpty()) {
            return Map.of();
        }
        SimpleEvaluationContext evaluationContext = readOnlyContext();
        Map<String, Object> root = context.root();
        Map<String, String> mapped = new LinkedHashMap<>();
        List<ActionDefinition> ordered = definitions.stream()
                .filter(definition -> definition.appliesTo(appId))
                .sorted(Comparator.comparingInt(ActionDefinition::sortIndex)
                        .thenComparingInt(definition -> definition.appId() == null ? 0 : 1))
                .toList();
        for (ActionDefinition definition : ordered) {
            if (isReservedClaim(definition.name())
                    || context.claims().containsKey(definition.name())) {
                continue;
            }
            Object value = PARSER.parseExpression(definition.expression())
                    .getValue(evaluationContext, root);
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value);
            if (!text.isBlank()) {
                mapped.put(definition.name(), text);
            }
        }
        return mapped;
    }

    private List<ActionDefinition> claimActions(String instId) {
        return claimActionCache.get(instId, key -> List.copyOf(
                actionRepository.findEnabled(key, ActionDefinition.HOOK_CLAIM_MAP)));
    }

    // HTTP hooks stay dormant outside the enterprise edition, like claim mappings.
    public List<ActionDefinition> preTokenActions(String instId) {
        if (!editionConfig.isEnterprise()) {
            return List.of();
        }
        return preTokenActionCache.get(instId, key -> List.copyOf(
                actionRepository.findEnabled(key, ActionDefinition.HOOK_HTTP_PRE_TOKEN)));
    }

    public static boolean isReservedClaim(String name) {
        return RESERVED_CLAIM_NAMES.contains(name);
    }

    private static SimpleEvaluationContext readOnlyContext() {
        return SimpleEvaluationContext
                .forPropertyAccessors(new MapAccessor(false),
                        DataBindingPropertyAccessor.forReadOnlyAccess())
                .withAssignmentDisabled()
                .build();
    }

    private ActionDraft validate(String instId, ActionDraft draft, boolean requireSecret) {
        String hookType = draft.hookType() == null
                ? "" : draft.hookType().trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_HOOK_TYPES.contains(hookType)) {
            throw new ValidationException("ACTION_HOOK_TYPE_INVALID",
                    "Unsupported action hook type: " + draft.hookType()
                            + "; supported: " + SUPPORTED_HOOK_TYPES);
        }
        String name = draft.name() == null ? "" : draft.name().trim();
        if (name.isEmpty()) {
            throw new ValidationException("ACTION_NAME_REQUIRED",
                    "Action name is required");
        }
        String appId = blankToNull(draft.appId());
        if (appId != null) {
            requireApp(instId, appId);
        }
        if (ActionDefinition.HOOK_HTTP_PRE_TOKEN.equals(hookType)) {
            return new ActionDraft(appId, name, hookType, optionalExpression(draft),
                    requireEndpoint(draft.endpoint()), validateSecret(draft.secret(), requireSecret),
                    draft.enabled(), draft.sortIndex());
        }
        if (isReservedClaim(name)) {
            throw new ValidationException("ACTION_NAME_RESERVED",
                    "Claim name is reserved: " + name);
        }
        String expression = draft.expression() == null ? "" : draft.expression().trim();
        if (expression.isEmpty()) {
            throw new ValidationException("ACTION_EXPRESSION_REQUIRED",
                    "Action expression is required");
        }
        requireParsable(expression);
        return new ActionDraft(appId, name, hookType, expression, null, null, draft.enabled(),
                draft.sortIndex());
    }

    private static String optionalExpression(ActionDraft draft) {
        return draft.expression() == null ? "" : draft.expression().trim();
    }

    private static String requireEndpoint(String endpoint) {
        String value = blankToNull(endpoint);
        if (value == null) {
            throw new ValidationException("ACTION_ENDPOINT_REQUIRED",
                    "An HTTP action requires an endpoint");
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException exception) {
            throw new ValidationException("ACTION_ENDPOINT_INVALID",
                    "Action endpoint is not a valid URI: " + value, exception);
        }
        String scheme = uri.getScheme();
        boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!httpScheme || blankToNull(uri.getHost()) == null) {
            throw new ValidationException("ACTION_ENDPOINT_INVALID",
                    "Action endpoint must be an absolute http or https URL: " + value);
        }
        return value;
    }

    private static String validateSecret(String secret, boolean required) {
        String value = blankToNull(secret);
        if (value == null) {
            if (required) {
                throw new ValidationException("ACTION_SECRET_REQUIRED",
                        "An HTTP action requires a signing secret");
            }
            return null;
        }
        if (value.length() < MIN_SECRET_LENGTH) {
            throw new ValidationException("ACTION_SECRET_INVALID",
                    "Action signing secret must be at least " + MIN_SECRET_LENGTH
                            + " characters");
        }
        return value;
    }

    private static void requireParsable(String expression) {
        try {
            PARSER.parseExpression(expression);
        } catch (ExpressionException exception) {
            throw new ValidationException("ACTION_EXPRESSION_INVALID",
                    "Action expression cannot be parsed: " + exception.getMessage(), exception);
        }
    }

    private void requireApp(String instId, String appId) {
        Apps app = appsService.get(appId, true);
        if (app == null || !instId.equals(app.getInstId())) {
            throw new ValidationException("ACTION_APP_INVALID",
                    "Application is not part of the current institution: " + appId);
        }
    }

    private void invalidate(String instId) {
        claimActionCache.invalidate(instId);
        preTokenActionCache.invalidate(instId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}