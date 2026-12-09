package cn.tolim.brainid.mgt.common.web;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LongIdsRequest(
        @NotEmpty @Size(max = 1000) List<@NotNull Long> ids) {
}