package cn.tolim.brainid.mgpt.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;

public final class NotificationViews {

    private NotificationViews() {
    }

    public record Template(
            String id,
            String code,
            String channel,
            String locale,
            String subject,
            String body,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record TemplateRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 16) String channel,
            @NotBlank @Size(max = 16) String locale,
            @Size(max = 255) String subject,
            @NotBlank String body,
            Integer status) {
    }

    public record TemplateTestRequest(
            @NotBlank @Size(max = 255) String recipient,
            @Size(max = 50) Map<String, String> variables) {
    }

    public record DeliveryLog(
            String id,
            String channel,
            String recipient,
            String templateCode,
            String status,
            String error,
            Instant createdDate) {
    }
}