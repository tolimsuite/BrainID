package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record GroupMemberAddRequest(
        @NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 45) String> memberIds,
        @Size(max = 45) String type) {
}