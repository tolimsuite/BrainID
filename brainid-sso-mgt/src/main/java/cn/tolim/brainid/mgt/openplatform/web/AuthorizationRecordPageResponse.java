package cn.tolim.brainid.mgt.openplatform.web;

import java.util.List;

public record AuthorizationRecordPageResponse(
        List<AuthorizationRecordItem> items, int page, int size, long total) {
}