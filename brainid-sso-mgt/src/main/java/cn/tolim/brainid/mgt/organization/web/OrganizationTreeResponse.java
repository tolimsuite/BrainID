package cn.tolim.brainid.mgt.organization.web;

import java.util.List;

public record OrganizationTreeResponse(long total, List<OrganizationNode> items) {
}