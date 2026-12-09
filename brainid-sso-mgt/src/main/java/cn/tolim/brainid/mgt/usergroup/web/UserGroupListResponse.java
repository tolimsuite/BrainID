package cn.tolim.brainid.mgt.usergroup.web;

import java.util.List;

public record UserGroupListResponse(long total, List<UserGroupNode> items) {
}