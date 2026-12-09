package cn.tolim.brainid.mgt.application.web;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ApplicationCreateRequest(
        @NotBlank
        @Pattern(regexp = "[a-z][a-z0-9._-]{2,63}", message = "must be a valid application code")
        String clientId,
        @NotBlank @Size(max = 128) String name,
        @Size(max = 700000) String logo,
        @Size(max = 1000) String intro,
        @NotBlank @Size(max = 128) String secret,
        @Size(max = 512) String homeUrl,
        @Size(max = 1024) String oneKeyLoginUrl,
        @NotEmpty @Size(max = 20) List<@NotBlank @Size(max = 512) String> redirectUris,
        @Pattern(regexp = "(?i)active|disabled", message = "must be active or disabled")
        String status,
        boolean isPublic,
        boolean receivePush,
        @Size(max = 512) String pushUrl,
        boolean pushLogout,
        boolean directTicket,
        boolean proxyCaptcha) {
}