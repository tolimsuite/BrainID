package cn.tolim.brainid.protocol.ldap.directory;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.SearchResultEntry;

public final class LdapEntryMapper {

    public static final String PROVIDER = "ldap";

    private final LdapProperties properties;

    public LdapEntryMapper(LdapProperties properties) {
        this.properties = properties;
    }

    public ExternalIdentityProfile toProfile(SearchResultEntry entry) {
        return new ExternalIdentityProfile(
                externalIdentity(entry),
                entry.getAttributeValue(properties.displayNameAttribute()),
                entry.getAttributeValue(properties.emailAttribute()),
                entry.getAttributeValue(properties.phoneAttribute()));
    }

    public DirectoryUser toDirectoryUser(SearchResultEntry entry) {
        return new DirectoryUser(toProfile(entry), isActive(entry));
    }

    public List<String> requestedAttributeNames() {
        Set<String> attributes = new LinkedHashSet<>();
        attributes.add(properties.idAttribute());
        attributes.add(properties.displayNameAttribute());
        attributes.add(properties.emailAttribute());
        attributes.add(properties.phoneAttribute());
        if (properties.activeAttribute() != null) {
            attributes.add(properties.activeAttribute());
        }
        return List.copyOf(attributes);
    }

    private ExternalIdentity externalIdentity(SearchResultEntry entry) {
        String externalId = entry.getAttributeValue(properties.idAttribute());
        if (externalId == null || externalId.isBlank()) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.ENTRY_INVALID,
                    "ldap entry is missing the id attribute '" + properties.idAttribute() + "'");
        }
        try {
            return new ExternalIdentity(PROVIDER, externalId.strip());
        } catch (IllegalArgumentException e) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.ENTRY_INVALID,
                    "ldap id attribute '" + properties.idAttribute() + "' is not a valid external id",
                    e);
        }
    }

    private boolean isActive(SearchResultEntry entry) {
        String activeAttribute = properties.activeAttribute();
        if (activeAttribute == null) {
            return true;
        }
        Attribute attribute = entry.getAttribute(activeAttribute);
        if (attribute == null) {
            return true;
        }
        String[] values = attribute.getValues();
        if (values.length == 0) {
            return true;
        }
        if (values.length > 1) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.ENTRY_INVALID,
                    "ldap attribute '" + activeAttribute + "' must have a single value for active status");
        }
        return parseActive(activeAttribute, values[0]);
    }

    private static boolean parseActive(String attributeName, String value) {
        String normalized = value.strip().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "true", "1", "active" -> true;
            case "false", "0", "disabled" -> false;
            default -> throw new LdapDirectoryException(
                    LdapErrorCodes.ENTRY_INVALID,
                    "ldap attribute '" + attributeName + "' has unsupported active status value '"
                            + value + "'");
        };
    }
}