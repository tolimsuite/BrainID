package cn.tolim.brainid.mgpt.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserMergeRequest(
        @NotBlank @Size(max = 45) String sourceUserId) {
}