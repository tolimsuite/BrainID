package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @NotBlank @Size(max = 100) String username,
        @Size(min = 8, max = 200) String password,
        @Size(max = 45) String displayName,
        @Email @Size(max = 45) String email,
        @Size(max = 45) String mobile,
        @Size(max = 45) String orgId,
        Boolean active) {
}