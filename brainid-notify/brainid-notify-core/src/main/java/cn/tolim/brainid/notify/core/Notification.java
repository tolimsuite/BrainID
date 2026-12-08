package cn.tolim.brainid.notify.core;

public record Notification(NotificationChannel channel, String recipient, String subject, String body) {

    public Notification {
        if (channel == null) {
            throw new IllegalArgumentException("channel must not be null");
        }
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("body must not be blank");
        }
        subject = normalizeSubject(subject);
    }

    private static String normalizeSubject(String subject) {
        return subject == null || subject.isBlank() ? null : subject;
    }
}