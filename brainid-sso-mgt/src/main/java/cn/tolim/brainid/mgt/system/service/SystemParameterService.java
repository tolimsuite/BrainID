package cn.tolim.brainid.mgt.system.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.system.persistence.SystemParameterGroupEntity;
import cn.tolim.brainid.mgt.system.persistence.SystemParameterGroupMapper;
import cn.tolim.brainid.mgt.system.web.CaptchaSettingsUpdateRequest;
import cn.tolim.brainid.mgt.system.web.CaptchaSettingsView;
import cn.tolim.brainid.mgt.system.web.GlobalParametersUpdateRequest;
import cn.tolim.brainid.mgt.system.web.GlobalParametersView;
import cn.tolim.brainid.mgt.system.web.PasswordParametersUpdateRequest;
import cn.tolim.brainid.mgt.system.web.PasswordParametersView;
import cn.tolim.brainid.mgt.system.web.SessionParametersUpdateRequest;
import cn.tolim.brainid.mgt.system.web.SessionParametersView;

public class SystemParameterService {

    private static final String GLOBAL = "global";
    private static final String SESSION = "session";
    private static final String PASSWORD = "password";
    private static final String CAPTCHA = "captcha";
    private static final Map<String, Integer> SESSION_PRESETS = new LinkedHashMap<>();
    private static final Map<String, Integer> ACTIVE_PRESETS = new LinkedHashMap<>();

    static {
        SESSION_PRESETS.put("1h", 3600);
        SESSION_PRESETS.put("6h", 21_600);
        SESSION_PRESETS.put("1d", 86_400);
        SESSION_PRESETS.put("7d", 604_800);
        SESSION_PRESETS.put("30d", 2_592_000);
        SESSION_PRESETS.put("1y", 31_536_000);
        SESSION_PRESETS.put("custom", 0);
        ACTIVE_PRESETS.put("1h", 3600);
        ACTIVE_PRESETS.put("6h", 21_600);
        ACTIVE_PRESETS.put("1d", 86_400);
        ACTIVE_PRESETS.put("7d", 604_800);
        ACTIVE_PRESETS.put("30d", 2_592_000);
        ACTIVE_PRESETS.put("custom", 0);
    }

    private final SystemParameterGroupMapper mapper;
    private final AuditRecorder audit;

    public SystemParameterService(SystemParameterGroupMapper mapper, AuditRecorder audit) {
        this.mapper = mapper;
        this.audit = audit;
    }

    public GlobalParametersView getGlobal() {
        Map<String, Object> settings = settings(GLOBAL);
        return new GlobalParametersView(
                bool(settings, "recoverPasswordEnabled", true),
                bool(settings, "passwordLoginEnabled", true),
                bool(settings, "phoneLoginEnabled", true),
                bool(settings, "emailLoginEnabled", true));
    }

    public GlobalParametersView updateGlobal(GlobalParametersUpdateRequest request) {
        requireAll(request.recoverPasswordEnabled(), request.passwordLoginEnabled(),
                request.phoneLoginEnabled(), request.emailLoginEnabled());
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("recoverPasswordEnabled", request.recoverPasswordEnabled());
        settings.put("passwordLoginEnabled", request.passwordLoginEnabled());
        settings.put("phoneLoginEnabled", request.phoneLoginEnabled());
        settings.put("emailLoginEnabled", request.emailLoginEnabled());
        save(GLOBAL, settings);
        return getGlobal();
    }

    public SessionParametersView getSession() {
        Map<String, Object> settings = settings(SESSION);
        return new SessionParametersView(
                string(settings, "sessionValidityPreset", "30d"),
                integer(settings, "sessionValiditySeconds", 2_592_000),
                bool(settings, "activeTimeoutEnabled", false),
                string(settings, "activeTimeoutPreset", "1h"),
                integer(settings, "activeTimeoutSeconds", 3600),
                integer(settings, "maxLoginCount", 60),
                integer(settings, "lockoutWindowHours", 1),
                integer(settings, "lockoutMaxAttempts", 20),
                false);
    }

    public SessionParametersView updateSession(SessionParametersUpdateRequest request) {
        if (request.activeTimeoutEnabled() == null) {
            throw invalid("activeTimeoutEnabled is required");
        }
        int validitySeconds = resolvePreset(
                "sessionValidityPreset", request.sessionValidityPreset(),
                request.sessionValiditySeconds(), SESSION_PRESETS);
        int activeSeconds = resolvePreset(
                "activeTimeoutPreset", request.activeTimeoutPreset(),
                request.activeTimeoutSeconds(), ACTIVE_PRESETS);
        int maxLogin = requireRange("maxLoginCount", request.maxLoginCount(), 1, 1000);
        int lockoutHours = requireRange("lockoutWindowHours", request.lockoutWindowHours(), 1, 168);
        int lockoutAttempts = requireRange("lockoutMaxAttempts", request.lockoutMaxAttempts(), 1, 100);
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("sessionValidityPreset", request.sessionValidityPreset());
        settings.put("sessionValiditySeconds", validitySeconds);
        settings.put("activeTimeoutEnabled", request.activeTimeoutEnabled());
        settings.put("activeTimeoutPreset", request.activeTimeoutPreset());
        settings.put("activeTimeoutSeconds", activeSeconds);
        settings.put("maxLoginCount", maxLogin);
        settings.put("lockoutWindowHours", lockoutHours);
        settings.put("lockoutMaxAttempts", lockoutAttempts);
        save(SESSION, settings);
        return getSession();
    }

    public PasswordParametersView getPassword() {
        Map<String, Object> settings = settings(PASSWORD);
        return new PasswordParametersView(
                integer(settings, "minLength", 6),
                integer(settings, "maxLength", 30),
                bool(settings, "requireDigit", true),
                bool(settings, "requireLetter", true),
                bool(settings, "requireSpecial", false),
                integer(settings, "minClasses", 2),
                integer(settings, "expiryDays", 180),
                integer(settings, "remindDays", 7),
                bool(settings, "storePlaintext", true),
                integer(settings, "hashIterations", 100_000));
    }

    public PasswordParametersView updatePassword(PasswordParametersUpdateRequest request) {
        requireAll(request.requireDigit(), request.requireLetter(), request.requireSpecial(),
                request.storePlaintext());
        int minLength = requireRange("minLength", request.minLength(), 6, 64);
        int maxLength = requireRange("maxLength", request.maxLength(), 6, 128);
        if (maxLength < minLength) {
            throw invalid("maxLength must not be less than minLength");
        }
        int classes = (request.requireDigit() ? 1 : 0)
                + (request.requireLetter() ? 1 : 0)
                + (request.requireSpecial() ? 1 : 0);
        int minClasses = requireRange("minClasses", request.minClasses(), 1, 3);
        if (minClasses > classes) {
            throw invalid("minClasses must not exceed the enabled character classes");
        }
        int expiryDays = requireRange("expiryDays", request.expiryDays(), 0, 3650);
        int remindDays = requireRange("remindDays", request.remindDays(), 0, 3650);
        if (expiryDays > 0 && remindDays > expiryDays) {
            throw invalid("remindDays must not exceed expiryDays");
        }
        int iterations = requireRange("hashIterations", request.hashIterations(), 10_000, 1_000_000);
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("minLength", minLength);
        settings.put("maxLength", maxLength);
        settings.put("requireDigit", request.requireDigit());
        settings.put("requireLetter", request.requireLetter());
        settings.put("requireSpecial", request.requireSpecial());
        settings.put("minClasses", minClasses);
        settings.put("expiryDays", expiryDays);
        settings.put("remindDays", remindDays);
        settings.put("storePlaintext", request.storePlaintext());
        settings.put("hashIterations", iterations);
        save(PASSWORD, settings);
        return getPassword();
    }

    public CaptchaSettingsView getCaptcha() {
        Map<String, Object> settings = settings(CAPTCHA);
        return new CaptchaSettingsView(
                bool(settings, "adminLogin", true),
                bool(settings, "passwordLogin", true),
                bool(settings, "phoneLogin", true),
                bool(settings, "emailLogin", true),
                bool(settings, "recoverPassword", true),
                bool(settings, "bindPhone", true),
                bool(settings, "securityVerify", true),
                bool(settings, "changePhone", true),
                bool(settings, "changeEmail", true));
    }

    public CaptchaSettingsView updateCaptcha(CaptchaSettingsUpdateRequest request) {
        List<Boolean> values = List.of(request.adminLogin(), request.passwordLogin(),
                request.phoneLogin(), request.emailLogin(), request.recoverPassword(),
                request.bindPhone(), request.securityVerify(), request.changePhone(),
                request.changeEmail());
        if (values.stream().anyMatch(value -> value == null)) {
            throw invalid("every captcha switch is required");
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("adminLogin", request.adminLogin());
        settings.put("passwordLogin", request.passwordLogin());
        settings.put("phoneLogin", request.phoneLogin());
        settings.put("emailLogin", request.emailLogin());
        settings.put("recoverPassword", request.recoverPassword());
        settings.put("bindPhone", request.bindPhone());
        settings.put("securityVerify", request.securityVerify());
        settings.put("changePhone", request.changePhone());
        settings.put("changeEmail", request.changeEmail());
        save(CAPTCHA, settings);
        return getCaptcha();
    }

    private Map<String, Object> settings(String group) {
        SystemParameterGroupEntity entity = mapper.selectById(group);
        return entity == null || entity.getSettings() == null ? Map.of() : entity.getSettings();
    }

    private void save(String group, Map<String, Object> settings) {
        SystemParameterGroupEntity existing = mapper.selectById(group);
        SystemParameterGroupEntity entity = existing == null
                ? new SystemParameterGroupEntity() : existing;
        entity.setGroupKey(group);
        entity.setSettings(settings);
        if (existing == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("system parameters were modified concurrently");
        }
        audit.record("SYSTEM_PARAMETERS_UPDATED", AuditOutcome.SUCCESS, "system", group,
                Map.of("group", group));
    }

    private static int resolvePreset(
            String field, String preset, Integer customSeconds, Map<String, Integer> allowed) {
        String value = preset == null ? "" : preset.strip();
        if (!allowed.containsKey(value)) {
            throw invalid(field + " is not supported");
        }
        if ("custom".equals(value)) {
            return requireRange(field + "Seconds", customSeconds, 60, 31_536_000);
        }
        return allowed.get(value);
    }

    private static int requireRange(String field, Integer value, int min, int max) {
        if (value == null || value < min || value > max) {
            throw invalid(field + " must be between " + min + " and " + max);
        }
        return value;
    }

    private static void requireAll(Boolean... values) {
        for (Boolean value : values) {
            if (value == null) {
                throw invalid("every field is required");
            }
        }
    }

    private static boolean bool(Map<String, Object> settings, String key, boolean fallback) {
        Object value = settings.get(key);
        return value instanceof Boolean bool ? bool : fallback;
    }

    private static int integer(Map<String, Object> settings, String key, int fallback) {
        Object value = settings.get(key);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private static String string(Map<String, Object> settings, String key, String fallback) {
        Object value = settings.get(key);
        return value instanceof String text ? text : fallback;
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}