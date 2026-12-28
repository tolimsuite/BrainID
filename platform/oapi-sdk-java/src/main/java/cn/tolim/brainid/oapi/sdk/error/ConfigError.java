package cn.tolim.brainid.oapi.sdk.error;

/** Thrown when SDK configuration is missing or invalid. */
public class ConfigError extends BaseException {
    public ConfigError(String message) {
        super("config_error", message);
    }

    public ConfigError(String message, Throwable cause) {
        super("config_error", message, cause);
    }
}
