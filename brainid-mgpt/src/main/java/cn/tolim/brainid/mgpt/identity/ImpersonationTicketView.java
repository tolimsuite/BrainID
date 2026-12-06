package cn.tolim.brainid.mgpt.identity;

public record ImpersonationTicketView(
        String ticket,
        String targetUserId,
        int expiresInSeconds) {
}