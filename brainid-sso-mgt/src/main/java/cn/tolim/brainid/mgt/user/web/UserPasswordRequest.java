package cn.tolim.brainid.mgt.user.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserPasswordRequest(
        @NotBlank @Size(max = 128) String password) {
}