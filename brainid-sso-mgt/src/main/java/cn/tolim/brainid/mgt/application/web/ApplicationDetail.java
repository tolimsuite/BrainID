package cn.tolim.brainid.mgt.application.web;

import java.time.Instant;
import java.util.List;

public record ApplicationDetail(
        long id,
        String clientId,
        String name,
        String logo,
        String intro,
        List<String> redirectUris,
        String status,
        boolean isPublic,
        boolean receivePush,
        String pushUrl,
        boolean pushLogout,
        boolean directTicket,
        boolean proxyCaptcha,
        String homeUrl,
        String oneKeyLoginUrl,
        boolean secretConfigured,
        Instant createdAt,
        Instant updatedAt) {
}