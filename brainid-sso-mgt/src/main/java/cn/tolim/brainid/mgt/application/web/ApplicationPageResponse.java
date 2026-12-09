package cn.tolim.brainid.mgt.application.web;

import java.util.List;

public record ApplicationPageResponse(long total, int page, int size, List<ApplicationNode> items) {
}