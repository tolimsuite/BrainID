package cn.tolim.brainid.authentication.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailCodeRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email) {
}