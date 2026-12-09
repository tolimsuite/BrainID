package cn.tolim.brainid.mgt.user.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @NotBlank @Size(max = 64) String loginName,
        @NotBlank @Size(max = 128) String displayName,
        @NotBlank @Size(max = 128) String password) {
}