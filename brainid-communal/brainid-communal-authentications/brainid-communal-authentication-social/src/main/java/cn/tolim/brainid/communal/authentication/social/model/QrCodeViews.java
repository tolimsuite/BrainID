package cn.tolim.brainid.communal.authentication.social.model;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;

public final class QrCodeViews {

    private QrCodeViews() {
    }

    public record Ticket(String ticket, String pollToken, String scanUrl, int expiresIn) {
    }

    public record Status(String status, String message, AuthJwt token) {
    }
}
