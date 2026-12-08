package cn.tolim.brainid.communal.event.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.signature.HmacSignatures;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.domain.WebhookSubscriptionStatus;
import cn.tolim.brainid.communal.event.error.EventErrorCodes;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WebhookSubscriptionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookSubscriptionService.class);

    private final WebhookSubscriptionRepository subscriptions;
    private final HmacSignatures hmacSignatures;
    private final Clock clock;

    public WebhookSubscriptionService(
            WebhookSubscriptionRepository subscriptions, HmacSignatures hmacSignatures, Clock clock) {
        this.subscriptions = subscriptions;
        this.hmacSignatures = hmacSignatures;
        this.clock = clock;
    }

    public WebhookSubscription register(String url, Collection<String> eventTypes) {
        String validUrl = requireValidUrl(url);
        List<String> normalizedEventTypes = normalizeEventTypes(eventTypes);
        WebhookSubscription subscription = subscriptions.create(
                validUrl, hmacSignatures.createKey(), normalizedEventTypes, clock.instant());
        LOGGER.info("webhook subscription registered: id={}", subscription.id());
        return subscription;
    }

    public WebhookSubscription disable(long id) {
        WebhookSubscription subscription = subscriptions.find(id)
                .orElseThrow(() -> new NotFoundException(
                        EventErrorCodes.WEBHOOK_SUBSCRIPTION_NOT_FOUND, "webhook subscription not found: " + id));
        if (subscription.status() == WebhookSubscriptionStatus.DISABLED) {
            return subscription;
        }
        subscriptions.disable(id, clock.instant());
        WebhookSubscription disabled = subscriptions.find(id)
                .orElseThrow(() -> new IllegalStateException("webhook subscription missing after disable: " + id));
        LOGGER.info("webhook subscription disabled: id={}", id);
        return disabled;
    }

    public List<WebhookSubscription> listActiveFor(String eventType) {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        return subscriptions.listActiveFor(eventType);
    }

    private static String requireValidUrl(String url) {
        if (url == null || url.isBlank()) {
            throw invalidUrl();
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new ValidationException(
                    EventErrorCodes.WEBHOOK_URL_INVALID, "url must be an absolute http or https URL", e);
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || uri.getHost() == null
                || uri.getHost().isBlank()
                || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw invalidUrl();
        }
        return url;
    }

    private static ValidationException invalidUrl() {
        return new ValidationException(
                EventErrorCodes.WEBHOOK_URL_INVALID, "url must be an absolute http or https URL");
    }

    private static List<String> normalizeEventTypes(Collection<String> eventTypes) {
        if (eventTypes == null || eventTypes.isEmpty()) {
            throw new ValidationException(
                    EventErrorCodes.WEBHOOK_EVENT_TYPES_INVALID, "eventTypes must not be empty");
        }
        TreeSet<String> normalized = new TreeSet<>();
        for (String eventType : eventTypes) {
            if (eventType == null || eventType.isBlank()) {
                throw new ValidationException(
                        EventErrorCodes.WEBHOOK_EVENT_TYPES_INVALID, "eventTypes must not contain blank values");
            }
            normalized.add(eventType.strip());
        }
        return List.copyOf(normalized);
    }
}