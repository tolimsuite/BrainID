package cn.tolim.brainid.mgt.application.web;

import java.time.Instant;
import java.util.List;

public record ApplicationNode(
        long id,
        String clientId,
        String name,
        String logo,
        String intro,
        List<String> redirectUris,
        String status,
        boolean isPublic,
        boolean receivePush,
        Instant createdAt,
        Instant updatedAt) {
}