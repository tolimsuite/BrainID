package cn.tolim.brainid.mgt.organization.web;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OrganizationReorderRequest(
        Long parentId,
        @NotEmpty @Size(max = 1000) List<@NotNull Long> orderedIds) {
}