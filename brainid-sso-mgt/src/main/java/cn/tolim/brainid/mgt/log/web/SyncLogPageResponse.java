package cn.tolim.brainid.mgt.log.web;

import java.util.List;

public record SyncLogPageResponse(List<SyncLogItem> items, int page, int size, long total) {
}