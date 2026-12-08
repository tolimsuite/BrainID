package cn.tolim.brainid.notify.core.template;

public record NotificationTemplate(String subject, String body) {

    public NotificationTemplate {
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("body must not be blank");
        }
        subject = subject == null || subject.isBlank() ? null : subject;
    }
}