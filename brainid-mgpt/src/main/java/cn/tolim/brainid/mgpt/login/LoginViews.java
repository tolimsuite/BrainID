package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.config.InstitutionView;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public final class LoginViews {

    private LoginViews() {
    }

    public record CongressRequest(@NotBlank String congress) {
    }

    public record LoginOptions(InstitutionView inst, String captcha, String state) {
    }

    public record LoginRequest(
            String congress,
            String username,
            String password,
            String state,
            String captcha,
            String otpCaptcha,
            String remeberMe,
            String authType,
            String jwtToken,
            String onlineTicket,
            String provider,
            String code,
            String message,
            String instId,
            List<String> grantedAuthority,
            String mobile) {
    }

    public record AuthToken(
            int twoFactor,
            String ticket,
            String type,
            String token,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("expired") int expiresIn,
            String remeberMe,
            String id,
            String name,
            String username,
            String displayName,
            String email,
            String instId,
            String instName,
            int passwordSetType,
            List<String> authorities) {
    }
}
