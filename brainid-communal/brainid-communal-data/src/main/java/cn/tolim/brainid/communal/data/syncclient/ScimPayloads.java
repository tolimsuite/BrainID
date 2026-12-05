package cn.tolim.brainid.communal.data.syncclient;

import java.util.List;

public final class ScimPayloads {

    public static final String USER_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:User";
    public static final String GROUP_SCHEMA = "urn:ietf:params:scim:schemas:core:2.0:Group";

    private ScimPayloads() {
    }

    public record ScimUser(
            List<String> schemas,
            String externalId,
            String userName,
            String displayName,
            Name name,
            List<Email> emails,
            List<PhoneNumber> phoneNumbers,
            boolean active,
            List<GroupReference> groups) {
    }

    public record Name(String givenName, String familyName) {
    }

    public record Email(String value, String type, boolean primary) {
    }

    public record PhoneNumber(String value, String type) {
    }

    public record GroupReference(String value, String display) {
    }

    public record ScimGroup(
            List<String> schemas,
            String externalId,
            String displayName,
            List<Member> members) {
    }

    public record Member(String value, String display) {
    }
}