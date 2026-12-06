package cn.tolim.brainid.communal.data.idm.impersonation;

public record ImpersonationTicket(
        String ticketId,
        String actorId,
        String actorName,
        String targetId,
        String instId,
        String reason,
        long issuedAt,
        long expiresAt) {
}