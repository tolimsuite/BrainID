package cn.tolim.brainid.mgpt.config;

import java.util.Date;
import java.util.List;

public final class ConfigurationViews {

    private ConfigurationViews() {
    }

    public record EmailSender(
            String id,
            String account,
            String credentials,
            String smtpHost,
            Integer port,
            int sslSwitch,
            String sender,
            String encoding,
            String protocol,
            int status,
            String instId,
            String instName,
            String description,
            String createdBy,
            Date createdDate,
            String modifiedBy,
            Date modifiedDate) {
    }

    public record LdapContext(
            String id,
            String product,
            String providerUrl,
            String principal,
            String credentials,
            String filters,
            String basedn,
            String msadDomain,
            String sslSwitch,
            String accountMapping,
            String trustStore,
            String trustStorePassword,
            String description,
            String createdBy,
            String modifiedBy,
            Date createdDate,
            Date modifiedDate,
            int status,
            String instId,
            String instName) {
    }

    public record PasswordPolicy(
            String id,
            int minLength,
            int maxLength,
            int lowerCase,
            int upperCase,
            int digits,
            int specialChar,
            int attempts,
            int duration,
            int expiration,
            int username,
            int history,
            int dictionary,
            int alphabetical,
            int numerical,
            int qwerty,
            int occurances,
            int randomPasswordLength,
            List<String> policMessageList) {
    }

    public record SmsProvider(
            String id,
            String provider,
            String providerName,
            String message,
            String appKey,
            String appSecret,
            String templateId,
            String signName,
            String smsSdkAppId,
            String description,
            String createdBy,
            String modifiedBy,
            Date createdDate,
            Date modifiedDate,
            int status,
            String instId,
            String instName) {
    }

    public record SocialProvider(
            String id,
            String provider,
            String providerName,
            String icon,
            String clientId,
            String clientSecret,
            String agentId,
            String display,
            long sortIndex,
            String scanCode,
            int status,
            String instId,
            String instName,
            String redirectUri,
            String accountId,
            String bindTime,
            String unBindTime,
            String lastLoginTime,
            String state,
            boolean userBind,
            String createdBy,
            String modifiedBy,
            Date createdDate,
            Date modifiedDate) {
    }
}
