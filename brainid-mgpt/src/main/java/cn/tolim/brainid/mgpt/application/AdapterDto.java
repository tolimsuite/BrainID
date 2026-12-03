package cn.tolim.brainid.mgpt.application;

import jakarta.validation.constraints.NotBlank;

public record AdapterDto(
        @NotBlank
        String id,
        int sortIndex,
        String createdBy,
        String createdDate,
        String modifiedBy,
        String modifiedDate,
        String description,
        @NotBlank
        String name,
        String protocol,
        String adapter) {
}
