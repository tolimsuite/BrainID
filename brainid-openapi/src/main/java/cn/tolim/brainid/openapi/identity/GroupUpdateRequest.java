package cn.tolim.brainid.openapi.identity;

import jakarta.validation.constraints.Size;

public record GroupUpdateRequest(
        @Size(max = 100) String name,
        @Size(max = 45) String code) {
}