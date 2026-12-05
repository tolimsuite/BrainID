package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.event.EventPage;
import cn.tolim.brainid.communal.data.event.EventRecord;
import cn.tolim.brainid.communal.data.event.UrlGuard;
import cn.tolim.brainid.communal.data.event.WebhookPayload;
import cn.tolim.brainid.communal.data.event.WebhookSender;
import cn.tolim.brainid.communal.data.event.WebhookSignature;
import cn.tolim.brainid.communal.data.event.WebhookSubscription;
import cn.tolim.brainid.communal.data.event.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WebhookApplicationService {

    private static final String AGGREGATE = "webhook_subscription";

    private final WebhookSubscriptionRepository subscriptionRepository;
    private final UrlGuard urlGuard;
    private final WebhookSender sender;
    private final AuditEventPublisher publisher;
    private final Clock clock;

    public WebhookApplicationService(WebhookSubscriptionRepository subscriptionRepository,
                                     UrlGuard urlGuard,
                                     WebhookSender sender,
                                     AuditEventPublisher publisher,
                                     Clock clock) {
        this.subscriptionRepository = subscriptionRepository;
        this.urlGuard = urlGuard;
        this.sender = sender;
        this.publisher = publisher;
        this.clock = clock;
    }

    public EventViews.Page<WebhookViews.WebhookView> fetch(Integer page, Integer size,
                                                           UserInfo currentUser) {
        String instId = currentUser.getInstId();
        int pageNumber = EventPage.pageNumber(page);
        int pageSize = EventPage.pageSize(size);
        long total = subscriptionRepository.count(instId);
        List<WebhookViews.WebhookView> rows = subscriptionRepository
                .page(instId, pageSize, (pageNumber - 1) * pageSize)
                .stream()
                .map(WebhookApplicationService::view)
                .toList();
        return new EventViews.Page<>(pageNumber, pageSize, total, rows);
    }

    public WebhookViews.WebhookView create(WebhookViews.WebhookRequest request,
                                           UserInfo currentUser) {
        urlGuard.validate(request.url());
        WebhookSubscription subscription = new WebhookSubscription(UUID.randomUUID().toString(),
                currentUser.getInstId(), request.name().trim(), request.url().trim(),
                request.secret(), storedEventTypes(request.eventTypes()),
                WebhookSubscription.ACTIVE, currentUser.getUsername(), clock.instant());
        subscriptionRepository.insert(subscription);
        publish("WEBHOOK_SUBSCRIPTION_CREATED", subscription, currentUser);
        return view(subscription);
    }

    public WebhookViews.WebhookView update(String id, WebhookViews.WebhookRequest request,
                                           UserInfo currentUser) {
        WebhookSubscription existing = require(id, currentUser.getInstId());
        urlGuard.validate(request.url());
        WebhookSubscription updated = new WebhookSubscription(existing.id(), existing.instId(),
                request.name().trim(), request.url().trim(), request.secret(),
                storedEventTypes(request.eventTypes()), existing.status(),
                existing.createdBy(), existing.createdDate());
        if (!subscriptionRepository.update(updated)) {
            throw new NotFoundException("WEBHOOK_SUBSCRIPTION_NOT_FOUND",
                    "Webhook subscription was not found: " + id);
        }
        publish("WEBHOOK_SUBSCRIPTION_UPDATED", updated, currentUser);
        return view(updated);
    }

    public void delete(String id, UserInfo currentUser) {
        WebhookSubscription existing = require(id, currentUser.getInstId());
        if (!subscriptionRepository.delete(existing.instId(), existing.id())) {
            throw new NotFoundException("WEBHOOK_SUBSCRIPTION_NOT_FOUND",
                    "Webhook subscription was not found: " + id);
        }
        publish("WEBHOOK_SUBSCRIPTION_DELETED", existing, currentUser);
    }

    public WebhookViews.WebhookTestResult test(String id, UserInfo currentUser) {
        WebhookSubscription subscription = require(id, currentUser.getInstId());
        EventRecord probe = new EventRecord("test", null, subscription.instId(), null,
                currentUser.getId(), currentUser.getUsername(), "WEBHOOK_TEST", AGGREGATE,
                subscription.id(), "{}", null, "", clock.instant());
        String body = WebhookPayload.body(probe);
        WebhookSender.Result result = sender.post(URI.create(subscription.url()), "WEBHOOK_TEST",
                body, WebhookSignature.sign(subscription.secret(), body));
        return new WebhookViews.WebhookTestResult(result.delivered(), result.statusCode(),
                result.error());
    }

    private WebhookSubscription require(String id, String instId) {
        WebhookSubscription subscription = subscriptionRepository.findById(instId, id);
        if (subscription == null) {
            throw new NotFoundException("WEBHOOK_SUBSCRIPTION_NOT_FOUND",
                    "Webhook subscription was not found: " + id);
        }
        return subscription;
    }

    private static String storedEventTypes(List<String> eventTypes) {
        String joined = WebhookSubscription.joinEventTypes(eventTypes);
        if (joined.length() > 1024) {
            throw new ValidationException("WEBHOOK_EVENT_TYPES_TOO_LONG",
                    "Webhook event types must fit 1024 characters when stored");
        }
        return joined;
    }

    private void publish(String eventType, WebhookSubscription subscription,
                         UserInfo currentUser) {
        publisher.publish(subscription.instId(), null, currentUser.getId(),
                currentUser.getUsername(), eventType, AGGREGATE, subscription.id(),
                Map.of("name", subscription.name(), "url", subscription.url()));
    }

    private static WebhookViews.WebhookView view(WebhookSubscription subscription) {
        return new WebhookViews.WebhookView(subscription.id(), subscription.name(),
                subscription.url(), subscription.eventTypeList(), subscription.status(),
                subscription.createdBy(), subscription.createdDate());
    }
}