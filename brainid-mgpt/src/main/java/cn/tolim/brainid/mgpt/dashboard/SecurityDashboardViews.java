package cn.tolim.brainid.mgpt.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class SecurityDashboardViews {

    private SecurityDashboardViews() {
    }

    public record FailedLoginDay(LocalDate date, long count) {
    }

    public record FailedLoginReason(String reason, long count) {
    }

    public record RiskyLogins(long low, long medium, long high) {
    }

    public record MfaAdoption(long usersWithMfa, long totalActiveUsers,
                              BigDecimal percentage) {
    }

    public record InvitationSummary(long pending, long accepted) {
    }

    public record EventTypeCount(String type, long count) {
    }

    public record EventSummary(long total, List<EventTypeCount> byType) {
    }

    public record SecurityReport(
            List<FailedLoginDay> failedLoginsByDay,
            List<FailedLoginReason> failedLoginsByReason,
            RiskyLogins riskyLogins,
            MfaAdoption mfaAdoption,
            long activeSessions,
            InvitationSummary invitations,
            EventSummary events) {
    }
}