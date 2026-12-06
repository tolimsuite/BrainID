package cn.tolim.brainid.communal.data.appbranding;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class AppLoginBrandingService {

    public static final int MAX_CUSTOM_CSS_LENGTH = 20000;

    private static final Pattern HEX_COLOR =
            Pattern.compile("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$");

    private static final Pattern HTTPS_URL = Pattern.compile("^https?://", Pattern.CASE_INSENSITIVE);

    private static final Pattern IMAGE_DATA_URL =
            Pattern.compile("^data:image/", Pattern.CASE_INSENSITIVE);

    private final AppLoginBrandingRepository repository;

    public AppLoginBrandingService(AppLoginBrandingRepository repository) {
        this.repository = repository;
    }

    public AppLoginBranding save(String instId, String appId, String updatedBy,
                                 AppLoginBrandingDraft draft) {
        AppLoginBranding branding = new AppLoginBranding(
                appId,
                instId,
                trimmed(draft.displayName()),
                logoUrl(draft.logoUrl()),
                color("backgroundColor", draft.backgroundColor()),
                color("primaryColor", draft.primaryColor()),
                trimmed(draft.footerText()),
                customCss(draft.customCss()),
                updatedBy,
                Instant.now());
        repository.upsert(branding);
        return branding;
    }

    public Optional<AppLoginBranding> find(String instId, String appId) {
        return repository.find(instId, appId);
    }

    public Optional<AppLoginBranding> findForLogin(String appId) {
        return repository.findByAppId(appId);
    }

    private static String trimmed(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String color(String field, String value) {
        String normalized = trimmed(value);
        if (normalized == null) {
            return null;
        }
        if (!HEX_COLOR.matcher(normalized).matches()) {
            throw new ValidationException("LOGIN_BRANDING_COLOR_INVALID",
                    field + " must be a hex color such as #1f6feb: " + normalized);
        }
        return normalized.toLowerCase(Locale.ROOT);
    }

    private static String logoUrl(String value) {
        String normalized = trimmed(value);
        if (normalized == null) {
            return null;
        }
        if (!HTTPS_URL.matcher(normalized).lookingAt()
                && !IMAGE_DATA_URL.matcher(normalized).lookingAt()) {
            throw new ValidationException("LOGIN_BRANDING_LOGO_URL_INVALID",
                    "logoUrl must be an http(s) or data:image URL: " + normalized);
        }
        return normalized;
    }

    private static String customCss(String value) {
        String normalized = trimmed(value);
        if (normalized == null) {
            return null;
        }
        if (normalized.length() > MAX_CUSTOM_CSS_LENGTH) {
            throw new ValidationException("LOGIN_BRANDING_CUSTOM_CSS_TOO_LARGE",
                    "customCss exceeds " + MAX_CUSTOM_CSS_LENGTH + " characters");
        }
        // Script tags never belong in the login style override and would run in every visitor's browser.
        if (normalized.toLowerCase(Locale.ROOT).contains("<script")) {
            throw new ValidationException("LOGIN_BRANDING_CUSTOM_CSS_REJECTED",
                    "customCss must not contain script tags");
        }
        return normalized;
    }
}