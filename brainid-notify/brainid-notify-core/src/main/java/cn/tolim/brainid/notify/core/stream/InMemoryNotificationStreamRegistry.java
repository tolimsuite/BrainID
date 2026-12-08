package cn.tolim.brainid.notify.core.stream;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import cn.tolim.brainid.notify.core.model.StoredNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class InMemoryNotificationStreamRegistry implements NotificationStream {

    private static final Logger LOGGER = LoggerFactory.getLogger(InMemoryNotificationStreamRegistry.class);

    private final Map<String, Set<Subscriber>> subscribers = new ConcurrentHashMap<>();

    @Override
    public NotificationSubscription subscribe(String recipient, Consumer<StoredNotification> listener) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (listener == null) {
            throw new IllegalArgumentException("listener must not be null");
        }
        Subscriber subscriber = new Subscriber(recipient, listener);
        subscribers.computeIfAbsent(recipient, key -> ConcurrentHashMap.newKeySet()).add(subscriber);
        return subscriber;
    }

    @Override
    public void publish(StoredNotification notification) {
        if (notification == null) {
            throw new IllegalArgumentException("notification must not be null");
        }
        for (Subscriber subscriber : subscribers.getOrDefault(notification.recipient(), Set.of())) {
            try {
                subscriber.listener.accept(notification);
            } catch (RuntimeException exception) {
                // a failed transport listener must not block delivery to the other subscribers
                LOGGER.warn("notification stream listener failed", exception);
            }
        }
    }

    private final class Subscriber implements NotificationSubscription {

        private final String recipient;
        private final Consumer<StoredNotification> listener;

        private Subscriber(String recipient, Consumer<StoredNotification> listener) {
            this.recipient = recipient;
            this.listener = listener;
        }

        @Override
        public void close() {
            subscribers.computeIfPresent(recipient, (key, registered) -> {
                registered.remove(this);
                return registered.isEmpty() ? null : registered;
            });
        }
    }
}