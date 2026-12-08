package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public record RedisKeyDeleteRequest(
        @NotEmpty @Size(max = 200) List<@NotBlank @Size(max = 512) String> keys) {
}