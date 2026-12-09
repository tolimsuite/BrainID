package cn.tolim.brainid.mgt.integration.records.web;

import java.util.List;

public record ExternalAuthorizationPageResponse(
        List<ExternalAuthorizationItem> items, int page, int size, long total) {
}