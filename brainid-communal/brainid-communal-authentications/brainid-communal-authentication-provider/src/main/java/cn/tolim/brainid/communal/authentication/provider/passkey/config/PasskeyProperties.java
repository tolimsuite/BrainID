package cn.tolim.brainid.communal.authentication.provider.passkey.config;

import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "brainid.login.passkey")
public class PasskeyProperties {

    private boolean enabled = false;

    private RelyingParty relyingParty = new RelyingParty();

    private Authenticator authenticator = new Authenticator();

    private Challenge challenge = new Challenge();

    private UserLimits userLimits = new UserLimits();

    private Session session = new Session();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public RelyingParty getRelyingParty() {
        return relyingParty;
    }

    public void setRelyingParty(RelyingParty relyingParty) {
        this.relyingParty = relyingParty;
    }

    public Authenticator getAuthenticator() {
        return authenticator;
    }

    public void setAuthenticator(Authenticator authenticator) {
        this.authenticator = authenticator;
    }

    public Challenge getChallenge() {
        return challenge;
    }

    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
    }

    public UserLimits getUserLimits() {
        return userLimits;
    }

    public void setUserLimits(UserLimits userLimits) {
        this.userLimits = userLimits;
    }

    public Session getSession() {
        return session;
    }

    public void setSession(Session session) {
        this.session = session;
    }

    public void validateConfiguration() {
        if (!enabled) {
            return;
        }
        if (!StringUtils.isNotBlank(relyingParty.getId())
                || relyingParty.getAllowedOrigins() == null
                || relyingParty.getAllowedOrigins().isEmpty()) {
            throw new IllegalStateException(
                    "Passkey is enabled but PASSKEY_RP_ID or "
                            + "PASSKEY_ALLOWED_ORIGINS is not configured");
        }
    }

    public static class RelyingParty {
        private String name = "BrainID";

        private String id;

        private String icon;

        private List<String> allowedOrigins = List.of();

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getIcon() {
            return icon;
        }

        public void setIcon(String icon) {
            this.icon = icon;
        }

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins == null ? List.of()
                    : allowedOrigins.stream().filter(StringUtils::isNotBlank).toList();
        }
    }

    public static class Authenticator {
        private String attachment = "platform";

        private String userVerification = "required";

        private String attestation = "none";

        private boolean requireResidentKey = false;

        public String getAttachment() {
            return attachment;
        }

        public void setAttachment(String attachment) {
            this.attachment = attachment;
        }

        public String getUserVerification() {
            return userVerification;
        }

        public void setUserVerification(String userVerification) {
            this.userVerification = userVerification;
        }

        public String getAttestation() {
            return attestation;
        }

        public void setAttestation(String attestation) {
            this.attestation = attestation;
        }

        public boolean isRequireResidentKey() {
            return requireResidentKey;
        }

        public void setRequireResidentKey(boolean requireResidentKey) {
            this.requireResidentKey = requireResidentKey;
        }
    }

    public static class Challenge {
        private int length = 32;

        private int expireMinutes = 5;

        private long timeoutMs = 60000;

        private boolean autoCleanup = true;

        private int cleanupIntervalHours = 1;

        public int getLength() {
            return length;
        }

        public void setLength(int length) {
            this.length = length;
        }

        public int getExpireMinutes() {
            return expireMinutes;
        }

        public void setExpireMinutes(int expireMinutes) {
            this.expireMinutes = expireMinutes;
        }

        public long getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public boolean isAutoCleanup() {
            return autoCleanup;
        }

        public void setAutoCleanup(boolean autoCleanup) {
            this.autoCleanup = autoCleanup;
        }

        public int getCleanupIntervalHours() {
            return cleanupIntervalHours;
        }

        public void setCleanupIntervalHours(int cleanupIntervalHours) {
            this.cleanupIntervalHours = cleanupIntervalHours;
        }
    }

    public static class UserLimits {
        private int maxPasskeysPerUser = 5;

        private boolean allowDuplicateDevices = false;

        public int getMaxPasskeysPerUser() {
            return maxPasskeysPerUser;
        }

        public void setMaxPasskeysPerUser(int maxPasskeysPerUser) {
            this.maxPasskeysPerUser = maxPasskeysPerUser;
        }

        public boolean isAllowDuplicateDevices() {
            return allowDuplicateDevices;
        }

        public void setAllowDuplicateDevices(boolean allowDuplicateDevices) {
            this.allowDuplicateDevices = allowDuplicateDevices;
        }
    }

    public static class Session {
        private int authSessionExpireMinutes = 30;

        public int getAuthSessionExpireMinutes() {
            return authSessionExpireMinutes;
        }

        public void setAuthSessionExpireMinutes(int authSessionExpireMinutes) {
            this.authSessionExpireMinutes = authSessionExpireMinutes;
        }

    }
}
