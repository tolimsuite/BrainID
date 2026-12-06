package cn.tolim.brainid.sso.uc;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class UcTokenViews {

    private UcTokenViews() {
    }

    public record TokenCreate(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 20)
            List<@NotBlank @Pattern(regexp = "[A-Za-z0-9._:/-]{1,64}") String> scopes,
            @Min(1) Integer expiresInDays) {
    }

    public record Token(
            String id,
            String name,
            String tokenPrefix,
            List<String> scopes,
            String expiresAt,
            String lastUsed,
            String status,
            String createdDate) {
    }

    public record IssuedToken(
            String id,
            String name,
            String tokenPrefix,
            List<String> scopes,
            String expiresAt,
            String status,
            String createdDate,
            String token) {
    }

    public record TokenPage(
            List<Token> items,
            int page,
            int size,
            long total) {
    }
}