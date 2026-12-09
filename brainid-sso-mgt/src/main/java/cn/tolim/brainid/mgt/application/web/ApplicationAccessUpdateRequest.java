package cn.tolim.brainid.mgt.application.web;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationAccessUpdateRequest(
        @Size(max = 1000) List<@NotNull Long> organizationIds,
        @Size(max = 1000) List<@NotNull Long> userIds,
        @Size(max = 1000) List<@NotNull Long> groupIds) {
}