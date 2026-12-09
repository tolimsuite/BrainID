package cn.tolim.brainid.mgt.log.web;

import java.util.List;

public record AuditLogPageResponse(List<AuditLogItem> items, int page, int size, long total) {
}