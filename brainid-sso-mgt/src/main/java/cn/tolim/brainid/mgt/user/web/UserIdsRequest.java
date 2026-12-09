package cn.tolim.brainid.mgt.user.web;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserIdsRequest(
        @NotEmpty @Size(max = 1000) List<@NotNull Long> ids) {
}