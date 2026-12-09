package cn.tolim.brainid.mgt.user.web;

import java.util.List;

public record UserPageResponse(long total, int page, int size, List<UserSummary> items) {
}