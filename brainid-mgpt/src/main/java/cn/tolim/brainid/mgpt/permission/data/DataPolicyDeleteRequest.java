package cn.tolim.brainid.mgpt.permission.data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record DataPolicyDeleteRequest(@NotEmpty List<@NotBlank String> ids) {
}
