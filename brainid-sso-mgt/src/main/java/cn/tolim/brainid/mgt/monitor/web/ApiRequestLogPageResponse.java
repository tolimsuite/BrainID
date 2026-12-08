package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

public record ApiRequestLogPageResponse(
        List<ApiRequestLogItem> items,
        int page,
        int size,
        long total) {
}