package cn.tolim.brainid.mgt.application.web;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationIdsRequest(
        @NotEmpty @Size(max = 1000) List<@NotNull Long> ids) {
}