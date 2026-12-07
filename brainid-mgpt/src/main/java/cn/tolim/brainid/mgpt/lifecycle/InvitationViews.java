package cn.tolim.brainid.mgpt.lifecycle;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class InvitationViews {

    private InvitationViews() {
    }

    public record InvitationView(
            String id,
            String email,
            String orgId,
            String orgName,
            String status,
            Instant expires,
            String invitedBy,
            Instant createdDate,
            Instant acceptedDate) {
    }

    public record InvitationCreate(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(max = 45) String orgId,
            @Min(1) @Max(720) Integer ttlHours) {
    }

    public record InvitationCreated(
            String id,
            String email,
            String orgId,
            String orgName,
            String token,
            Instant expires,
            String status) {
    }

    public record InvitationPage(
            int page,
            int size,
            long total,
            List<InvitationView> rows) {
    }
}