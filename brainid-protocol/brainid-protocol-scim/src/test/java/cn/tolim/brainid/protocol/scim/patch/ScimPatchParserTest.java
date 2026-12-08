package cn.tolim.brainid.protocol.scim.patch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;

import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchTarget;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ScimPatchParserTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ScimPatchParser parser = new ScimPatchParser();

    @Test
    void parsesReplaceOfDisplayNameAndActive() {
        List<ScimPatchOperation> operations = parser.parse(List.of(
                input("replace", "displayName", "\"Alice Cooper\""),
                input("REPLACE", "active", "false")));

        assertThat(operations).containsExactly(
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.DISPLAY_NAME,
                        new ScimPatchValue.TextValue("Alice Cooper")),
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.ACTIVE,
                        new ScimPatchValue.BooleanValue(false)));
    }

    @Test
    void parsesAddAndRemoveOfMembers() {
        List<ScimPatchOperation> operations = parser.parse(List.of(
                input("add", "members", "[{\"value\":\"7\"},{\"value\":\"8\"}]"),
                input("remove", "members", "[{\"value\":\"8\"}]"),
                input("remove", "members", null)));

        assertThat(operations).containsExactly(
                new ScimPatchOperation(
                        ScimPatchOp.ADD,
                        ScimPatchTarget.MEMBERS,
                        new ScimPatchValue.MemberValues(List.of("7", "8"))),
                new ScimPatchOperation(
                        ScimPatchOp.REMOVE,
                        ScimPatchTarget.MEMBERS,
                        new ScimPatchValue.MemberValues(List.of("8"))),
                new ScimPatchOperation(
                        ScimPatchOp.REMOVE, ScimPatchTarget.MEMBERS, new ScimPatchValue.Absent()));
    }

    @Test
    void parsesPathlessOperationIntoAttributeOperations() {
        List<ScimPatchOperation> operations = parser.parse(List.of(
                input("replace", null, "{\"displayName\":\"Alice\",\"active\":true}")));

        assertThat(operations).containsExactly(
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.DISPLAY_NAME,
                        new ScimPatchValue.TextValue("Alice")),
                new ScimPatchOperation(
                        ScimPatchOp.REPLACE,
                        ScimPatchTarget.ACTIVE,
                        new ScimPatchValue.BooleanValue(true)));
    }

    @Test
    void acceptsSchemaUrnPrefixesAndMixedCasePaths() {
        List<ScimPatchOperation> operations = parser.parse(List.of(
                input("replace", "urn:ietf:params:scim:schemas:core:2.0:User:DisplayName", "\"Alice\"")));

        assertThat(operations).singleElement().satisfies(operation -> {
            assertThat(operation.target()).isEqualTo(ScimPatchTarget.DISPLAY_NAME);
            assertThat(operation.value()).isEqualTo(new ScimPatchValue.TextValue("Alice"));
        });
    }

    @Test
    void parsesRemoveWithoutValueAsAbsent() {
        List<ScimPatchOperation> operations = parser.parse(List.of(input("remove", "externalId", null)));

        assertThat(operations).containsExactly(new ScimPatchOperation(
                ScimPatchOp.REMOVE, ScimPatchTarget.EXTERNAL_ID, new ScimPatchValue.Absent()));
    }

    @Test
    void rejectsUnsupportedPatchOp() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("merge", "displayName", "\"Alice\""))))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE);
                    assertThat(exception.type().scimType()).isEqualTo("invalidValue");
                });
    }

    @Test
    void rejectsUnsupportedPatchPath() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("replace", "nickName", "\"alice\""))))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_PATH);
                    assertThat(exception.type().scimType()).isEqualTo("invalidPath");
                });
    }

    @Test
    void rejectsSubAttributePathFilters() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("remove", "members[value eq \"7\"]", null))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_PATH));
    }

    @Test
    void rejectsRemoveWithoutPath() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("remove", null, null))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_PATH));
    }

    @Test
    void rejectsRemoveWithValueForScalarAttribute() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("remove", "displayName", "\"Alice\""))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    @Test
    void rejectsAddWithoutValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("add", "displayName", null))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    @Test
    void rejectsActiveWithNonBooleanValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("replace", "active", "\"yes\""))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    @Test
    void rejectsDisplayNameWithNonTextValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("replace", "displayName", "42"))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    @Test
    void rejectsMemberWithoutValue() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("add", "members", "[{\"display\":\"Alice\"}]"))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    @Test
    void rejectsPathlessOperationThatIsNotAnObject() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> parser.parse(List.of(input("replace", null, "\"Alice\""))))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
    }

    private static ScimPatchInput input(String op, String path, String valueJson) {
        JsonNode value = valueJson == null ? null : JSON.readTree(valueJson);
        return new ScimPatchInput(op, path, value);
    }
}