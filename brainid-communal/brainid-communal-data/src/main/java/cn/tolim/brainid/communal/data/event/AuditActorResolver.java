package cn.tolim.brainid.communal.data.event;

import jakarta.servlet.http.HttpServletRequest;

public interface AuditActorResolver {

    // A field is null when the request carries no such identity; the audit filter owns the fallback.
    AuditActor resolve(HttpServletRequest request);
}