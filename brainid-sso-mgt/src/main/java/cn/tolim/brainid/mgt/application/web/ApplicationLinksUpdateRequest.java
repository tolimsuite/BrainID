package cn.tolim.brainid.mgt.application.web;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationLinksUpdateRequest(
        @Size(max = 100) List<@NotNull Long> applicationIds) {
}