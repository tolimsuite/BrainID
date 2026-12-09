package cn.tolim.brainid.mgt.integration.records.web;

import java.util.List;

public record BindingRecordPageResponse(List<BindingRecordItem> items, int page, int size, long total) {
}