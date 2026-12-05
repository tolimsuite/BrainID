package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.data.syncclient.ScimPayloads.Email;
import cn.tolim.brainid.communal.data.syncclient.ScimPayloads.GroupReference;
import cn.tolim.brainid.communal.data.syncclient.ScimPayloads.Name;
import cn.tolim.brainid.communal.data.syncclient.ScimPayloads.PhoneNumber;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

public final class ScimMapper {

    private static final String WORK = "work";

    private ScimMapper() {
    }

    public static ScimPayloads.ScimUser toUserPayload(ScimUserSource source) {
        return new ScimPayloads.ScimUser(
                List.of(ScimPayloads.USER_SCHEMA),
                source.id(),
                source.userName(),
                displayName(source),
                name(source),
                emails(source),
                phoneNumbers(source),
                source.status() == 1,
                groups(source));
    }

    public static ScimPayloads.ScimGroup toGroupPayload(ScimGroupSource source) {
        List<ScimPayloads.Member> members = source.members().stream()
                .map(member -> new ScimPayloads.Member(member.userId(), member.userName()))
                .toList();
        return new ScimPayloads.ScimGroup(
                List.of(ScimPayloads.GROUP_SCHEMA),
                source.id(),
                source.displayName(),
                members);
    }

    public static String escapeFilterValue(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String displayName(ScimUserSource source) {
        if (StringUtils.isNotBlank(source.displayName())) {
            return source.displayName();
        }
        String fullName = StringUtils.defaultString(source.givenName())
                + StringUtils.defaultString(source.familyName());
        return StringUtils.isBlank(fullName) ? source.userName() : fullName;
    }

    private static Name name(ScimUserSource source) {
        if (StringUtils.isBlank(source.givenName()) && StringUtils.isBlank(source.familyName())) {
            return null;
        }
        return new Name(blankToNull(source.givenName()), blankToNull(source.familyName()));
    }

    private static List<Email> emails(ScimUserSource source) {
        String workEmail = StringUtils.isNotBlank(source.workEmail())
                ? source.workEmail() : source.email();
        if (StringUtils.isBlank(workEmail)) {
            return List.of();
        }
        return List.of(new Email(workEmail, WORK, true));
    }

    private static List<PhoneNumber> phoneNumbers(ScimUserSource source) {
        String phone = StringUtils.isNotBlank(source.workPhoneNumber())
                ? source.workPhoneNumber() : source.mobile();
        if (StringUtils.isBlank(phone)) {
            return List.of();
        }
        return List.of(new PhoneNumber(phone, WORK));
    }

    private static List<GroupReference> groups(ScimUserSource source) {
        List<GroupReference> groups = new ArrayList<>();
        for (ScimGroupReference group : source.groups()) {
            groups.add(new GroupReference(group.groupId(), group.groupName()));
        }
        return groups;
    }

    private static String blankToNull(String value) {
        return StringUtils.isBlank(value) ? null : value;
    }
}