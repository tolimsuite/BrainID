package cn.tolim.brainid.mgpt.upstream;

import jakarta.validation.constraints.Size;

public record SamlAttributeMapping(
        @Size(max = 512) String username,
        @Size(max = 512) String email,
        @Size(max = 512) String displayName) {
}