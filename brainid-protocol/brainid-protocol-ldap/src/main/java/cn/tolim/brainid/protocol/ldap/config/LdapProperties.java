package cn.tolim.brainid.protocol.ldap.config;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

import cn.tolim.brainid.protocol.ldap.model.LdapServerAddress;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Filter;
import com.unboundid.ldap.sdk.LDAPException;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.ldap")
public record LdapProperties(
        List<String> urls,
        String bindDn,
        String bindPassword,
        String baseDn,
        @DefaultValue("(uid={0})") String userSearchFilter,
        @DefaultValue("uid") String idAttribute,
        @DefaultValue("cn") String displayNameAttribute,
        @DefaultValue("mail") String emailAttribute,
        @DefaultValue("mobile") String phoneAttribute,
        String activeAttribute,
        @DefaultValue("false") boolean startTls,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("10s") Duration responseTimeout,
        @DefaultValue("100") int pageSize,
        @DefaultValue("4") int poolSize,
        String trustStore,
        String trustStorePassword,
        @DefaultValue("PKCS12") String trustStoreType) {

    public static final int MAX_PAGE_SIZE = 1000;
    public static final int MAX_POOL_SIZE = 32;

    private static final String LOGIN_PLACEHOLDER = "{0}";
    private static final Pattern ATTRIBUTE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9.-]*");
    private static final Pattern TRUST_STORE_TYPE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public LdapProperties {
        urls = requireUrls(urls);
        bindDn = requireDistinguishedName(bindDn, "bindDn");
        bindPassword = requireText(bindPassword, "bindPassword");
        baseDn = requireDistinguishedName(baseDn, "baseDn");
        userSearchFilter = requireUserSearchFilter(userSearchFilter);
        idAttribute = requireAttributeName(idAttribute, "idAttribute");
        displayNameAttribute = requireAttributeName(displayNameAttribute, "displayNameAttribute");
        emailAttribute = requireAttributeName(emailAttribute, "emailAttribute");
        phoneAttribute = requireAttributeName(phoneAttribute, "phoneAttribute");
        activeAttribute = optionalAttributeName(activeAttribute, "activeAttribute");
        connectTimeout = requirePositive(connectTimeout, "connectTimeout");
        responseTimeout = requirePositive(responseTimeout, "responseTimeout");
        if (connectTimeout.toMillis() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "connectTimeout must not exceed " + Integer.MAX_VALUE + " milliseconds");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "pageSize must be between 1 and " + MAX_PAGE_SIZE + " but was " + pageSize);
        }
        if (poolSize < 1 || poolSize > MAX_POOL_SIZE) {
            throw new IllegalArgumentException(
                    "poolSize must be between 1 and " + MAX_POOL_SIZE + " but was " + poolSize);
        }
        trustStore = optionalTrustStore(trustStore);
        trustStorePassword = optionalTrustStorePassword(trustStorePassword, trustStore);
        trustStoreType = requireTrustStoreType(trustStoreType);
        requireStartTlsCompatible(startTls, urls);
    }

    public List<LdapServerAddress> serverAddresses() {
        return urls.stream().map(LdapServerAddress::parse).toList();
    }

    @Override
    public String toString() {
        return "LdapProperties[urls=" + urls
                + ", bindDn=" + bindDn
                + ", bindPassword=***"
                + ", baseDn=" + baseDn
                + ", userSearchFilter=" + userSearchFilter
                + ", idAttribute=" + idAttribute
                + ", displayNameAttribute=" + displayNameAttribute
                + ", emailAttribute=" + emailAttribute
                + ", phoneAttribute=" + phoneAttribute
                + ", activeAttribute=" + activeAttribute
                + ", startTls=" + startTls
                + ", connectTimeout=" + connectTimeout
                + ", responseTimeout=" + responseTimeout
                + ", pageSize=" + pageSize
                + ", poolSize=" + poolSize
                + ", trustStore=" + trustStore
                + ", trustStorePassword=" + (trustStorePassword == null ? "null" : "***")
                + ", trustStoreType=" + trustStoreType
                + "]";
    }

    private static List<String> requireUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            throw new IllegalArgumentException("urls must not be empty");
        }
        List<String> checked = List.copyOf(urls);
        for (String url : checked) {
            LdapServerAddress.parse(url);
        }
        return checked;
    }

    private static String requireDistinguishedName(String value, String name) {
        requireText(value, name);
        if (!DN.isValidDN(value)) {
            throw new IllegalArgumentException(name + " is not a valid LDAP distinguished name: " + value);
        }
        return value;
    }

    private static String requireUserSearchFilter(String value) {
        requireText(value, "userSearchFilter");
        int placeholder = value.indexOf(LOGIN_PLACEHOLDER);
        if (placeholder < 0
                || value.indexOf(LOGIN_PLACEHOLDER, placeholder + LOGIN_PLACEHOLDER.length()) >= 0) {
            throw new IllegalArgumentException(
                    "userSearchFilter must contain exactly one " + LOGIN_PLACEHOLDER
                            + " placeholder: " + value);
        }
        try {
            Filter.create(value.replace(LOGIN_PLACEHOLDER, "value"));
        } catch (LDAPException e) {
            throw new IllegalArgumentException("userSearchFilter is not a valid LDAP filter: " + value, e);
        }
        return value;
    }

    private static String requireAttributeName(String value, String name) {
        requireText(value, name);
        if (!ATTRIBUTE_NAME.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    name + " is not a valid LDAP attribute description: " + value);
        }
        return value;
    }

    private static String optionalAttributeName(String value, String name) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return requireAttributeName(value, name);
    }

    private static Duration requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be a positive duration");
        }
        return value;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static String optionalTrustStore(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        Path path;
        try {
            path = Path.of(value.strip());
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("trustStore is not a valid file path: " + value, e);
        }
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new IllegalArgumentException(
                    "trustStore must be a readable file but was " + value);
        }
        return path.toString();
    }

    private static String optionalTrustStorePassword(String value, String trustStore) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (trustStore == null) {
            throw new IllegalArgumentException("trustStorePassword requires a trustStore");
        }
        return value;
    }

    private static String requireTrustStoreType(String value) {
        if (value == null || !TRUST_STORE_TYPE.matcher(value.strip()).matches()) {
            throw new IllegalArgumentException(
                    "trustStoreType is not a valid key store type: " + value);
        }
        return value.strip();
    }

    private static void requireStartTlsCompatible(boolean startTls, List<String> urls) {
        if (!startTls) {
            return;
        }
        for (String url : urls) {
            if (LdapServerAddress.parse(url).useSsl()) {
                throw new IllegalArgumentException("startTls cannot be combined with an ldaps url: " + url);
            }
        }
    }
}