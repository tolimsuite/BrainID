package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.Modification;
import com.unboundid.ldap.sdk.ModificationType;
import com.unboundid.ldap.sdk.RDN;
import com.unboundid.ldap.sdk.ResultCode;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

// LDAP writes are applied to the communal services so both APIs enforce the same business rules.
public final class DirectoryMutationService {

    private final DirectoryEntryMapper mapper;
    private final DirectoryDataGateway gateway;

    public DirectoryMutationService(DirectoryEntryMapper mapper, DirectoryDataGateway gateway) {
        this.mapper = mapper;
        this.gateway = gateway;
    }

    public void add(Entry entry) throws LDAPException {
        DN dn = entry.getParsedDN();
        if (mapper.baseDn().equals(dn) || isContainer(dn)) {
            throw new LDAPException(ResultCode.ENTRY_ALREADY_EXISTS,
                    "The entry " + dn + " already exists");
        }
        DirectoryDn target = mapper.resolve(dn);
        switch (target) {
            case DirectoryDn.User user -> addUser(dn, entry, user.username());
            case DirectoryDn.Group group -> addGroup(dn, entry, group.code());
            case DirectoryDn.Organization organization ->
                    addOrganization(dn, entry, organization.code());
        }
    }

    public void modify(DN dn, List<Modification> modifications) throws LDAPException {
        if (mapper.baseDn().equals(dn) || isContainer(dn)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The entry " + dn + " is managed by the directory itself");
        }
        DirectoryDn target = mapper.resolve(dn);
        switch (target) {
            case DirectoryDn.User user -> modifyUser(user.username(), modifications);
            case DirectoryDn.Group group -> modifyGroup(group.code(), modifications);
            case DirectoryDn.Organization organization ->
                    modifyOrganization(organization.code(), modifications);
        }
    }

    public void delete(DN dn) throws LDAPException {
        if (mapper.baseDn().equals(dn)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The base entry cannot be deleted");
        }
        if (isContainer(dn)) {
            throw new LDAPException(ResultCode.NOT_ALLOWED_ON_NONLEAF,
                    "The container " + dn + " cannot be deleted");
        }
        DirectoryDn target = mapper.resolve(dn);
        switch (target) {
            case DirectoryDn.User user -> guarded(() -> {
                gateway.deleteUser(user.username());
                return null;
            });
            case DirectoryDn.Group group -> guarded(() -> {
                gateway.deleteGroup(group.code());
                return null;
            });
            case DirectoryDn.Organization organization -> guarded(() -> {
                gateway.deleteOrganization(organization.code());
                return null;
            });
        }
    }

    public void modifyDn(DN dn, RDN newRdn, DN newSuperior) throws LDAPException {
        if (mapper.baseDn().equals(dn) || isContainer(dn)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The entry " + dn + " cannot be renamed");
        }
        DirectoryDn target = mapper.resolve(dn);
        switch (target) {
            case DirectoryDn.User user -> renameUser(user.username(), newRdn, newSuperior);
            case DirectoryDn.Group group -> renameGroup(group.code(), newRdn, newSuperior);
            case DirectoryDn.Organization organization ->
                    renameOrMoveOrganization(organization.code(), newRdn, newSuperior);
        }
    }

    public void passwordModify(String userIdentity, byte[] oldPassword, byte[] newPassword)
            throws LDAPException {
        String username = resolveUserIdentity(userIdentity);
        if (newPassword == null) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "A new password must be supplied; the directory does not generate passwords");
        }
        String newValue = new String(newPassword, StandardCharsets.UTF_8);
        if (StringUtils.isBlank(newValue)) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                    "The new password of " + username + " must not be empty");
        }
        if (newValue.startsWith(DirectoryEntryMapper.PASSWORD_PREFIX)) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                    "Pre-encoded passwords are not accepted");
        }
        String oldValue = oldPassword == null ? null : new String(oldPassword, StandardCharsets.UTF_8);
        guarded(() -> {
            gateway.changePassword(username, oldValue, newValue);
            return null;
        });
    }

    private void addUser(DN dn, Entry entry, String username) throws LDAPException {
        assertRdnAttribute(entry, "uid", username);
        String familyName = firstValue(entry, "sn");
        if (StringUtils.isBlank(familyName)) {
            throw new LDAPException(ResultCode.OBJECT_CLASS_VIOLATION,
                    "A person entry requires the sn attribute; " + dn + " has none");
        }
        String encodedPassword = firstValue(entry, "userPassword");
        String clearPassword = null;
        if (encodedPassword != null) {
            if (encodedPassword.startsWith(DirectoryEntryMapper.PASSWORD_PREFIX)) {
                throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                        "Pre-encoded passwords are not accepted");
            }
            clearPassword = encodedPassword;
        }
        DirectoryUser user = new DirectoryUser(
                username,
                StringUtils.defaultIfBlank(firstValue(entry, "cn"), username),
                familyName,
                firstValue(entry, "givenName"),
                firstValue(entry, "mail"),
                firstValue(entry, "mobile"),
                firstValue(entry, "telephoneNumber"),
                firstValue(entry, "employeeNumber"),
                firstValue(entry, "title"),
                firstValue(entry, "ou"),
                firstValue(entry, "o"),
                null,
                ConstsStatus.ACTIVE);
        String password = clearPassword;
        guarded(() -> {
            gateway.createUser(user, password);
            return null;
        });
    }

    private void addGroup(DN dn, Entry entry, String code) throws LDAPException {
        assertRdnAttribute(entry, "cn", code);
        List<String> members = new ArrayList<>();
        for (String value : attributeValues(entry, "member")) {
            members.add(mapper.userOfMemberDn(parseDn(value)));
        }
        DirectoryGroup group = new DirectoryGroup(code, code,
                firstValue(entry, "description"), members, "static");
        guarded(() -> {
            gateway.createGroup(group);
            return null;
        });
    }

    private void addOrganization(DN dn, Entry entry, String code) throws LDAPException {
        assertRdnAttribute(entry, "ou", code);
        String parentCode = firstValue(entry, "parentCode");
        DirectoryOrganization organization =
                new DirectoryOrganization(code, code, firstValue(entry, "description"), parentCode);
        guarded(() -> {
            gateway.createOrganization(organization);
            return null;
        });
    }

    private void modifyUser(String username, List<Modification> modifications)
            throws LDAPException {
        DirectoryUser current = guarded(() -> gateway.findUser(username)
                .orElseThrow(() -> new NotFoundException("LDAP_USER_NOT_FOUND",
                        "The user " + username + " does not exist")));
        DirectoryUser desired = current;
        String newPassword = null;
        Integer newStatus = null;
        for (Modification modification : modifications) {
            String attribute = baseName(modification);
            switch (attribute) {
                case "userpassword" -> newPassword = passwordFrom(modification, username);
                case "nsaccountlock" -> newStatus = statusFrom(modification, username);
                case "cn" -> desired = withDisplayName(desired, singleText(modification, username));
                case "sn" -> desired = withFamilyName(desired, singleText(modification, username));
                case "givenname" -> desired = withGivenName(desired, singleText(modification, username));
                case "mail" -> desired = withEmail(desired, singleText(modification, username));
                case "mobile" -> desired = withMobile(desired, singleText(modification, username));
                case "telephonenumber" ->
                        desired = withTelephoneNumber(desired, singleText(modification, username));
                case "employeenumber" ->
                        desired = withEmployeeNumber(desired, singleText(modification, username));
                case "title" -> desired = withTitle(desired, singleText(modification, username));
                case "ou" -> desired = withDepartment(desired, singleText(modification, username));
                case "o" -> desired = withOrganization(desired, singleText(modification, username));
                default -> throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                        "The attribute " + attribute + " of " + username + " is not writable");
            }
        }
        if (!desired.equals(current)) {
            DirectoryUser updated = desired;
            guarded(() -> {
                gateway.updateUser(updated);
                return null;
            });
        }
        if (newPassword != null) {
            String password = newPassword;
            guarded(() -> {
                gateway.changePassword(username, null, password);
                return null;
            });
        }
        if (newStatus != null) {
            int status = newStatus;
            guarded(() -> {
                gateway.setUserStatus(username, status);
                return null;
            });
        }
    }

    private void modifyGroup(String code, List<Modification> modifications) throws LDAPException {
        DirectoryGroup current = guarded(() -> gateway.findGroup(code)
                .orElseThrow(() -> new NotFoundException("LDAP_GROUP_NOT_FOUND",
                        "The group " + code + " does not exist")));
        String description = current.description();
        List<String> members = new ArrayList<>(current.memberUsernames());
        boolean membersTouched = false;
        boolean descriptionTouched = false;
        for (Modification modification : modifications) {
            String attribute = baseName(modification);
            switch (attribute) {
                case "description" -> {
                    description = singleText(modification, code);
                    descriptionTouched = true;
                }
                case "member" -> {
                    members = applyMemberModification(modification, members, code);
                    membersTouched = true;
                }
                default -> throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                        "The attribute " + attribute + " of group " + code + " is not writable");
            }
        }
        if (descriptionTouched) {
            String desiredDescription = description;
            guarded(() -> {
                gateway.updateGroupDescription(code, desiredDescription);
                return null;
            });
        }
        if (membersTouched) {
            List<String> desiredMembers = List.copyOf(members);
            guarded(() -> {
                gateway.replaceGroupMembers(code, desiredMembers);
                return null;
            });
        }
    }

    private List<String> applyMemberModification(Modification modification, List<String> members,
                                                 String code) throws LDAPException {
        ModificationType type = modification.getModificationType();
        if (type == ModificationType.DELETE && modification.getAttribute().getValues().length == 0) {
            return new ArrayList<>();
        }
        List<String> desired = new ArrayList<>(members);
        List<String> values = new ArrayList<>();
        for (String value : modification.getAttribute().getValues()) {
            values.add(mapper.userOfMemberDn(parseDn(value)));
        }
        if (type == ModificationType.ADD) {
            for (String username : values) {
                if (desired.contains(username)) {
                    throw new LDAPException(ResultCode.ATTRIBUTE_OR_VALUE_EXISTS,
                            "The user " + username + " is already a member of group " + code);
                }
                desired.add(username);
            }
            return desired;
        }
        if (type == ModificationType.DELETE) {
            for (String username : values) {
                if (!desired.remove(username)) {
                    throw new LDAPException(ResultCode.NO_SUCH_ATTRIBUTE,
                            "The user " + username + " is not a member of group " + code);
                }
            }
            return desired;
        }
        if (type == ModificationType.REPLACE) {
            return values;
        }
        throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                "Unsupported modification of the member attribute");
    }

    private void modifyOrganization(String code, List<Modification> modifications)
            throws LDAPException {
        guarded(() -> gateway.findOrganization(code)
                .orElseThrow(() -> new NotFoundException("LDAP_ORGANIZATION_NOT_FOUND",
                        "The organization " + code + " does not exist")));
        String description = null;
        boolean descriptionTouched = false;
        String parentCode = null;
        boolean moveTouched = false;
        for (Modification modification : modifications) {
            String attribute = baseName(modification);
            switch (attribute) {
                case "description" -> {
                    description = singleText(modification, code);
                    descriptionTouched = true;
                }
                case "parentcode" -> {
                    parentCode = modification.getModificationType() == ModificationType.DELETE
                            ? null : singleText(modification, code);
                    moveTouched = true;
                }
                default -> throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                        "The attribute " + attribute + " of organization " + code
                                + " is not writable");
            }
        }
        if (descriptionTouched) {
            String desiredDescription = description;
            guarded(() -> {
                gateway.updateOrganizationDescription(code, desiredDescription);
                return null;
            });
        }
        if (moveTouched) {
            String desiredParent = parentCode;
            guarded(() -> {
                gateway.moveOrganization(code, desiredParent);
                return null;
            });
        }
    }

    private void renameUser(String username, RDN newRdn, DN newSuperior) throws LDAPException {
        if (newSuperior != null && !mapper.peopleDn().equals(newSuperior)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "Users cannot be moved out of " + mapper.peopleDn());
        }
        String newUsername = rdnValue(newRdn, "uid");
        guarded(() -> {
            gateway.renameUser(username, newUsername);
            return null;
        });
    }

    private void renameGroup(String code, RDN newRdn, DN newSuperior) throws LDAPException {
        if (newSuperior != null && !mapper.groupsDn().equals(newSuperior)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "Groups cannot be moved out of " + mapper.groupsDn());
        }
        String newCode = rdnValue(newRdn, "cn");
        guarded(() -> {
            gateway.renameGroup(code, newCode);
            return null;
        });
    }

    private void renameOrMoveOrganization(String code, RDN newRdn, DN newSuperior)
            throws LDAPException {
        String newCode = rdnValue(newRdn, "ou");
        String parentCode = null;
        if (newSuperior != null && !mapper.organizationsDn().equals(newSuperior)) {
            DirectoryDn moved = mapper.resolve(newSuperior);
            if (!(moved instanceof DirectoryDn.Organization parent)) {
                throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                        "An organization can only move below " + mapper.organizationsDn()
                                + " or another organization");
            }
            parentCode = parent.code();
        }
        String desiredParent = parentCode;
        guarded(() -> {
            gateway.renameOrganization(code, newCode);
            if (desiredParent != null) {
                gateway.moveOrganization(newCode, desiredParent);
            }
            return null;
        });
    }

    private String resolveUserIdentity(String userIdentity) throws LDAPException {
        if (StringUtils.isBlank(userIdentity)) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The password modify request must name the target user");
        }
        String identity = userIdentity.trim();
        if (StringUtils.startsWithIgnoreCase(identity, "u:")) {
            String username = identity.substring(2).trim();
            if (StringUtils.isBlank(username)) {
                throw new LDAPException(ResultCode.INVALID_DN_SYNTAX,
                        "The user identity " + userIdentity + " carries no username");
            }
            return username;
        }
        if (StringUtils.startsWithIgnoreCase(identity, "dn:")) {
            identity = identity.substring(3).trim();
        }
        DirectoryDn target = mapper.resolve(parseDn(identity));
        if (target instanceof DirectoryDn.User user) {
            return user.username();
        }
        throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                "Only user entries support password modify; got " + identity);
    }

    private String passwordFrom(Modification modification, String username) throws LDAPException {
        ModificationType type = modification.getModificationType();
        if (type == ModificationType.DELETE) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The password of " + username + " cannot be removed");
        }
        String value = singleText(modification, username);
        if (StringUtils.isBlank(value)) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                    "The password of " + username + " must not be empty");
        }
        if (value.startsWith(DirectoryEntryMapper.PASSWORD_PREFIX)) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                    "Pre-encoded passwords are not accepted");
        }
        return value;
    }

    private Integer statusFrom(Modification modification, String username) throws LDAPException {
        if (modification.getModificationType() == ModificationType.DELETE) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION,
                    "nsAccountLock of " + username + " requires an explicit value");
        }
        String value = singleText(modification, username);
        if ("true".equalsIgnoreCase(value)) {
            return ConstsStatus.INACTIVE;
        }
        if ("false".equalsIgnoreCase(value)) {
            return ConstsStatus.ACTIVE;
        }
        throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                "nsAccountLock of " + username + " must be true or false; got " + value);
    }

    private String singleText(Modification modification, String target) throws LDAPException {
        if (modification.getModificationType() == ModificationType.DELETE) {
            return "";
        }
        String[] values = modification.getAttribute().getValues();
        if (values.length != 1) {
            throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                    "Attribute " + baseName(modification) + " of " + target
                            + " must carry exactly one value");
        }
        return values[0];
    }

    private static String baseName(Modification modification) {
        return modification.getAttribute().getBaseName().toLowerCase(Locale.ROOT);
    }

    private static String firstValue(Entry entry, String attributeName) {
        Attribute attribute = entry.getAttribute(attributeName);
        return attribute == null ? null : attribute.getValue();
    }

    private static List<String> attributeValues(Entry entry, String attributeName) {
        Attribute attribute = entry.getAttribute(attributeName);
        return attribute == null ? List.of() : List.of(attribute.getValues());
    }

    private static void assertRdnAttribute(Entry entry, String attributeName, String expected)
            throws LDAPException {
        Attribute attribute = entry.getAttribute(attributeName);
        if (attribute == null) {
            return;
        }
        for (String value : attribute.getValues()) {
            if (expected.equalsIgnoreCase(value)) {
                return;
            }
        }
        throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                "The attribute " + attributeName + " of entry " + entry.getDN()
                        + " does not match its RDN value " + expected);
    }

    private static String rdnValue(RDN rdn, String attributeName) throws LDAPException {
        String[] names = rdn.getAttributeNames();
        String[] values = rdn.getAttributeValues();
        for (int index = 0; index < names.length; index++) {
            if (names[index].equalsIgnoreCase(attributeName)) {
                return values[index];
            }
        }
        throw new LDAPException(ResultCode.INVALID_DN_SYNTAX,
                "The new RDN does not carry " + attributeName);
    }

    private static DN parseDn(String value) throws LDAPException {
        try {
            return new DN(value);
        } catch (LDAPException exception) {
            throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                    "The value " + value + " is not a valid DN", exception);
        }
    }

    private boolean isContainer(DN dn) {
        return mapper.peopleDn().equals(dn) || mapper.groupsDn().equals(dn)
                || mapper.organizationsDn().equals(dn);
    }

    private static <T> T guarded(Supplier<T> operation) throws LDAPException {
        try {
            return operation.get();
        } catch (DirectoryDataRejected rejected) {
            throw new LDAPException(rejected.resultCode(), rejected.getMessage());
        } catch (NotFoundException notFound) {
            throw new LDAPException(ResultCode.NO_SUCH_OBJECT, notFound.getMessage());
        } catch (ConflictException conflict) {
            throw new LDAPException(ResultCode.ENTRY_ALREADY_EXISTS, conflict.getMessage());
        } catch (ValidationException validation) {
            throw new LDAPException(ResultCode.CONSTRAINT_VIOLATION, validation.getMessage());
        } catch (DomainException domain) {
            throw new LDAPException(ResultCode.OTHER, domain.getMessage());
        }
    }

    private static DirectoryUser withDisplayName(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), value, user.familyName(), user.givenName(),
                user.email(), user.mobile(), user.telephoneNumber(), user.employeeNumber(),
                user.title(), user.department(), user.organization(), user.password(),
                user.status());
    }

    private static DirectoryUser withFamilyName(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), value, user.givenName(),
                user.email(), user.mobile(), user.telephoneNumber(), user.employeeNumber(),
                user.title(), user.department(), user.organization(), user.password(),
                user.status());
    }

    private static DirectoryUser withGivenName(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(), value,
                user.email(), user.mobile(), user.telephoneNumber(), user.employeeNumber(),
                user.title(), user.department(), user.organization(), user.password(),
                user.status());
    }

    private static DirectoryUser withEmail(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), value, user.mobile(), user.telephoneNumber(),
                user.employeeNumber(), user.title(), user.department(), user.organization(),
                user.password(), user.status());
    }

    private static DirectoryUser withMobile(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), value, user.telephoneNumber(),
                user.employeeNumber(), user.title(), user.department(), user.organization(),
                user.password(), user.status());
    }

    private static DirectoryUser withTelephoneNumber(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), user.mobile(), value, user.employeeNumber(),
                user.title(), user.department(), user.organization(), user.password(),
                user.status());
    }

    private static DirectoryUser withEmployeeNumber(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), user.mobile(), user.telephoneNumber(), value,
                user.title(), user.department(), user.organization(), user.password(),
                user.status());
    }

    private static DirectoryUser withTitle(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), user.mobile(), user.telephoneNumber(),
                user.employeeNumber(), value, user.department(), user.organization(),
                user.password(), user.status());
    }

    private static DirectoryUser withDepartment(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), user.mobile(), user.telephoneNumber(),
                user.employeeNumber(), user.title(), value, user.organization(),
                user.password(), user.status());
    }

    private static DirectoryUser withOrganization(DirectoryUser user, String value) {
        return new DirectoryUser(user.username(), user.displayName(), user.familyName(),
                user.givenName(), user.email(), user.mobile(), user.telephoneNumber(),
                user.employeeNumber(), user.title(), user.department(), value,
                user.password(), user.status());
    }
}