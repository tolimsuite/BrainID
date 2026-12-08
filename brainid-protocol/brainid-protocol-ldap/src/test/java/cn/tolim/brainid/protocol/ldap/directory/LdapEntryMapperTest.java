package cn.tolim.brainid.protocol.ldap.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.protocol.ldap.LdapPropertiesBuilder;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.SearchResultEntry;
import org.junit.jupiter.api.Test;

class LdapEntryMapperTest {

    @Test
    void mapsIdentityAndOptionalProfileAttributes() {
        SearchResultEntry entry = entry(
                new Attribute("uid", " alice "),
                new Attribute("cn", " Alice Anderson "),
                new Attribute("mail", " Alice@Example.COM "),
                new Attribute("mobile", " +15550001 "));

        ExternalIdentityProfile profile = mapper(LdapPropertiesBuilder.create().build()).toProfile(entry);

        assertThat(profile.identity()).isEqualTo(new ExternalIdentity("ldap", "alice"));
        assertThat(profile.displayName()).isEqualTo("Alice Anderson");
        assertThat(profile.email()).isEqualTo("alice@example.com");
        assertThat(profile.phone()).isEqualTo("+15550001");
    }

    @Test
    void leavesAbsentOptionalAttributesNull() {
        SearchResultEntry entry = entry(new Attribute("uid", "alice"));

        ExternalIdentityProfile profile = mapper(LdapPropertiesBuilder.create().build()).toProfile(entry);

        assertThat(profile.displayName()).isNull();
        assertThat(profile.email()).isNull();
        assertThat(profile.phone()).isNull();
    }

    @Test
    void failsWhenTheIdAttributeIsMissing() {
        SearchResultEntry entry = entry(new Attribute("cn", "Alice"));

        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> mapper(LdapPropertiesBuilder.create().build()).toProfile(entry))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(LdapErrorCodes.ENTRY_INVALID);
                    assertThat(exception.getMessage()).contains("uid");
                });
    }

    @Test
    void failsWhenTheIdAttributeIsBlankOrTooLong() {
        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> mapper(LdapPropertiesBuilder.create().build())
                        .toProfile(entry(new Attribute("uid", " "))))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.ENTRY_INVALID));
        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> mapper(LdapPropertiesBuilder.create().build())
                        .toProfile(entry(new Attribute("uid", "x".repeat(256)))))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.ENTRY_INVALID));
    }

    @Test
    void interpretsSupportedActiveStatusValues() {
        Map<String, Boolean> expected = Map.of(
                "true", true,
                "TRUE", true,
                "1", true,
                "active", true,
                "Active", true,
                "false", false,
                "FALSE", false,
                "0", false,
                "disabled", false,
                "Disabled", false);
        LdapEntryMapper mapper = mapper(
                LdapPropertiesBuilder.create().activeAttribute("employeeType").build());

        expected.forEach((value, active) -> {
            DirectoryUser user = mapper.toDirectoryUser(entry(
                    new Attribute("uid", "alice"), new Attribute("employeeType", value)));

            assertThat(user.active()).as("active status '%s'", value).isEqualTo(active);
        });
    }

    @Test
    void treatsMissingActiveAttributeValueAsActive() {
        LdapEntryMapper mapper = mapper(
                LdapPropertiesBuilder.create().activeAttribute("employeeType").build());

        assertThat(mapper.toDirectoryUser(entry(new Attribute("uid", "alice"))).active()).isTrue();
    }

    @Test
    void ignoresActiveStatusWhenNoActiveAttributeIsConfigured() {
        LdapEntryMapper mapper = mapper(LdapPropertiesBuilder.create().build());

        DirectoryUser user = mapper.toDirectoryUser(entry(
                new Attribute("uid", "alice"), new Attribute("employeeType", "disabled")));

        assertThat(user.active()).isTrue();
    }

    @Test
    void failsOnUnsupportedActiveStatusValues() {
        LdapEntryMapper mapper = mapper(
                LdapPropertiesBuilder.create().activeAttribute("employeeType").build());
        SearchResultEntry entry = entry(
                new Attribute("uid", "alice"), new Attribute("employeeType", "locked"));

        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> mapper.toDirectoryUser(entry))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(LdapErrorCodes.ENTRY_INVALID);
                    assertThat(exception.getMessage()).contains("employeeType", "locked");
                });
    }

    @Test
    void failsOnMultiValuedActiveStatusAttributes() {
        LdapEntryMapper mapper = mapper(
                LdapPropertiesBuilder.create().activeAttribute("employeeType").build());
        SearchResultEntry entry = entry(
                new Attribute("uid", "alice"),
                new Attribute("employeeType", "active", "disabled"));

        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> mapper.toDirectoryUser(entry))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.ENTRY_INVALID));
    }

    @Test
    void requestsEachMappedAttributeOnce() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .idAttribute("cn")
                .displayNameAttribute("cn")
                .activeAttribute("employeeType")
                .build();

        assertThat(mapper(properties).requestedAttributeNames())
                .containsExactly("cn", "mail", "mobile", "employeeType");
    }

    private static LdapEntryMapper mapper(LdapProperties properties) {
        return new LdapEntryMapper(properties);
    }

    private static SearchResultEntry entry(Attribute... attributes) {
        return new SearchResultEntry("uid=entry,dc=example,dc=com", List.of(attributes));
    }
}