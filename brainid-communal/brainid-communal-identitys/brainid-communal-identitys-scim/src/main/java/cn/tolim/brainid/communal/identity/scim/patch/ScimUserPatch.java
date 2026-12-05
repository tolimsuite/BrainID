package cn.tolim.brainid.communal.identity.scim.patch;

import cn.tolim.brainid.communal.identity.scim.resources.ScimFormattedName;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUser;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUserEmail;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUserPhoneNumber;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ScimUserPatch {

    private static final String USER_NAME = "userName";
    private static final String ACTIVE = "active";
    private static final String NAME = "name";
    private static final String EMAILS = "emails";
    private static final String PHONE_NUMBERS = "phoneNumbers";

    private ScimUserPatch() {
    }

    static void apply(ScimUser user, ScimPatch patch) {
        for (ScimPatch.Operation operation : patch.normalized()) {
            ScimPatchPath path = ScimPatchPath.parse(operation.path());
            switch (path.attribute()) {
                case USER_NAME -> {
                    requireReplace(operation);
                    String userName = ScimPatchValues.text(operation);
                    if (StringUtils.isBlank(userName)) {
                        throw ScimPatchException.invalidValue("The userName must not be blank");
                    }
                    user.setUserName(userName);
                }
                case ACTIVE -> {
                    requireReplace(operation);
                    user.setActive(ScimPatchValues.bool(operation));
                }
                case "externalId" -> applySingleValue(operation, user::setExternalId);
                case "displayName" -> applySingleValue(operation, user::setDisplayName);
                case "title" -> applySingleValue(operation, user::setTitle);
                case NAME -> applyName(user, path, operation);
                case EMAILS -> applyEmails(user, path, operation);
                case PHONE_NUMBERS -> applyPhoneNumbers(user, path, operation);
                default -> throw ScimPatchException.invalidPath(operation.path());
            }
        }
    }

    private static void applySingleValue(ScimPatch.Operation operation,
                                         java.util.function.Consumer<String> setter) {
        if (operation.operation() == ScimPatch.PatchOp.REMOVE) {
            setter.accept(null);
            return;
        }
        setter.accept(ScimPatchValues.text(operation));
    }

    private static void applyName(ScimUser user, ScimPatchPath path,
                                  ScimPatch.Operation operation) {
        ScimFormattedName name = user.getName() == null
                ? new ScimFormattedName() : user.getName();
        if (!path.hasSubAttribute()) {
            if (operation.operation() == ScimPatch.PatchOp.REMOVE) {
                user.setName(null);
                return;
            }
            JsonNode value = operation.value();
            if (value == null || !value.isObject()) {
                throw ScimPatchException.invalidValue(
                        "The name attribute requires an object value");
            }
            assignName(name, "givenName", value);
            assignName(name, "familyName", value);
            assignName(name, "formatted", value);
            assignName(name, "middleName", value);
            assignName(name, "honorificPrefix", value);
            assignName(name, "honorificSuffix", value);
            user.setName(name);
            return;
        }
        String subAttribute = path.subAttribute();
        String value = operation.operation() == ScimPatch.PatchOp.REMOVE
                ? null : ScimPatchValues.text(operation);
        switch (subAttribute) {
            case "givenName" -> name.setGivenName(value);
            case "familyName" -> name.setFamilyName(value);
            case "formatted" -> name.setFormatted(value);
            case "middleName" -> name.setMiddleName(value);
            case "honorificPrefix" -> name.setHonorificPrefix(value);
            case "honorificSuffix" -> name.setHonorificSuffix(value);
            default -> throw ScimPatchException.invalidPath(operation.path());
        }
        user.setName(name);
    }

    private static void assignName(ScimFormattedName name, String field, JsonNode value) {
        JsonNode node = value.get(field);
        if (node == null) {
            return;
        }
        if (!node.isString()) {
            throw ScimPatchException.invalidValue(
                    "The name sub-attribute " + field + " requires a text value");
        }
        switch (field) {
            case "givenName" -> name.setGivenName(node.asString());
            case "familyName" -> name.setFamilyName(node.asString());
            case "formatted" -> name.setFormatted(node.asString());
            case "middleName" -> name.setMiddleName(node.asString());
            case "honorificPrefix" -> name.setHonorificPrefix(node.asString());
            case "honorificSuffix" -> name.setHonorificSuffix(node.asString());
            default -> throw ScimPatchException.invalidValue(
                    "Unsupported name sub-attribute: " + field);
        }
    }

    private static void applyEmails(ScimUser user, ScimPatchPath path,
                                    ScimPatch.Operation operation) {
        List<ScimUserEmail> emails = user.getEmails() == null
                ? new ArrayList<>() : new ArrayList<>(user.getEmails());
        if (path.filtered()) {
            applyFilteredEmail(emails, path, operation);
            user.setEmails(emails.isEmpty() ? null : emails);
            return;
        }
        if (path.hasSubAttribute()) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        switch (operation.operation()) {
            case ADD -> ScimPatchValues.nodes(operation).forEach(node ->
                    emails.add(email(node)));
            case REPLACE -> {
                emails.clear();
                ScimPatchValues.nodes(operation).forEach(node -> emails.add(email(node)));
            }
            case REMOVE -> removeEmails(emails, operation);
        }
        user.setEmails(emails.isEmpty() ? null : emails);
    }

    private static void applyFilteredEmail(List<ScimUserEmail> emails, ScimPatchPath path,
                                           ScimPatch.Operation operation) {
        if (!"type".equals(path.filterAttribute()) || !"value".equals(path.subAttribute())) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        String type = path.filterValue().toLowerCase(Locale.ROOT);
        if (operation.operation() == ScimPatch.PatchOp.REMOVE) {
            emails.removeIf(email -> type.equalsIgnoreCase(email.getType()));
            return;
        }
        String value = ScimPatchValues.textOrAttribute(operation);
        for (ScimUserEmail email : emails) {
            if (type.equalsIgnoreCase(email.getType())) {
                email.setValue(value);
                return;
            }
        }
        emails.add(new ScimUserEmail(value, type, false));
    }

    private static ScimUserEmail email(JsonNode node) {
        if (node.isString()) {
            return new ScimUserEmail(node.asString(), ScimUserEmail.UserEmailType.OTHER, false);
        }
        JsonNode typeNode = node.get("type");
        String type = typeNode != null && typeNode.isString()
                ? typeNode.asString() : ScimUserEmail.UserEmailType.OTHER;
        return new ScimUserEmail(
                ScimPatchValues.memberValue(node, EMAILS),
                type,
                ScimPatchValues.optionalBoolean(node, "primary"));
    }

    private static void removeEmails(List<ScimUserEmail> emails, ScimPatch.Operation operation) {
        if (operation.value() == null) {
            emails.clear();
            return;
        }
        for (JsonNode node : ScimPatchValues.nodes(operation)) {
            String value = ScimPatchValues.memberValue(node, EMAILS);
            emails.removeIf(email -> value.equals(email.getValue()));
        }
    }

    private static void applyPhoneNumbers(ScimUser user, ScimPatchPath path,
                                          ScimPatch.Operation operation) {
        List<ScimUserPhoneNumber> phones = user.getPhoneNumbers() == null
                ? new ArrayList<>() : new ArrayList<>(user.getPhoneNumbers());
        if (path.filtered()) {
            applyFilteredPhone(phones, path, operation);
            user.setPhoneNumbers(phones.isEmpty() ? null : phones);
            return;
        }
        if (path.hasSubAttribute()) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        switch (operation.operation()) {
            case ADD -> ScimPatchValues.nodes(operation).forEach(node ->
                    phones.add(phone(node)));
            case REPLACE -> {
                phones.clear();
                ScimPatchValues.nodes(operation).forEach(node -> phones.add(phone(node)));
            }
            case REMOVE -> removePhones(phones, operation);
        }
        user.setPhoneNumbers(phones.isEmpty() ? null : phones);
    }

    private static void applyFilteredPhone(List<ScimUserPhoneNumber> phones, ScimPatchPath path,
                                           ScimPatch.Operation operation) {
        if (!"type".equals(path.filterAttribute()) || !"value".equals(path.subAttribute())) {
            throw ScimPatchException.invalidPath(operation.path());
        }
        String type = path.filterValue().toLowerCase(Locale.ROOT);
        if (operation.operation() == ScimPatch.PatchOp.REMOVE) {
            phones.removeIf(phone -> type.equalsIgnoreCase(phone.getType()));
            return;
        }
        String value = ScimPatchValues.textOrAttribute(operation);
        for (ScimUserPhoneNumber phone : phones) {
            if (type.equalsIgnoreCase(phone.getType())) {
                phone.setValue(value);
                return;
            }
        }
        phones.add(new ScimUserPhoneNumber(value, type, false));
    }

    private static ScimUserPhoneNumber phone(JsonNode node) {
        if (node.isString()) {
            return new ScimUserPhoneNumber(node.asString(),
                    ScimUserPhoneNumber.UserPhoneNumberType.MOBILE, false);
        }
        JsonNode typeNode = node.get("type");
        String type = typeNode != null && typeNode.isString()
                ? typeNode.asString() : ScimUserPhoneNumber.UserPhoneNumberType.MOBILE;
        return new ScimUserPhoneNumber(
                ScimPatchValues.memberValue(node, PHONE_NUMBERS),
                type,
                ScimPatchValues.optionalBoolean(node, "primary"));
    }

    private static void removePhones(List<ScimUserPhoneNumber> phones,
                                     ScimPatch.Operation operation) {
        if (operation.value() == null) {
            phones.clear();
            return;
        }
        for (JsonNode node : ScimPatchValues.nodes(operation)) {
            String value = ScimPatchValues.memberValue(node, PHONE_NUMBERS);
            phones.removeIf(phone -> value.equals(phone.getValue()));
        }
    }

    private static void requireReplace(ScimPatch.Operation operation) {
        if (operation.operation() != ScimPatch.PatchOp.REPLACE) {
            throw ScimPatchException.invalidPath(operation.path());
        }
    }
}