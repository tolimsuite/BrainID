package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

class MigrationMappingTest {

    @Test
    void parsesUserOrganizationAndGroupColumns() {
        MigrationMapping mapping = MigrationMapping.parse("""
                {
                  "users": {"username": "login", "email": "mail"},
                  "organizations": {"orgCode": "dept"},
                  "groups": {"groupCode": "group"}
                }
                """);

        assertThat(mapping.users()).containsExactly(entry("username", "login"),
                entry("email", "mail"));
        assertThat(mapping.organizations()).containsExactly(entry("orgCode", "dept"));
        assertThat(mapping.groups()).containsExactly(entry("groupCode", "group"));
    }

    @Test
    void treatsMissingSectionsAsEmpty() {
        MigrationMapping mapping = MigrationMapping.parse("""
                {"users": {"username": "login"}}
                """);

        assertThat(mapping.organizations()).isEmpty();
        assertThat(mapping.groups()).isEmpty();
    }

    @Test
    void requiresTheUsernameField() {
        assertThatThrownBy(() -> MigrationMapping.parse("""
                {"users": {"email": "mail"}}
                """))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_MAPPING_USERNAME_REQUIRED"));
    }

    @Test
    void rejectsAPasswordMappingField() {
        assertThatThrownBy(() -> MigrationMapping.parse("""
                {"users": {"username": "login", "password": "pwd"}}
                """))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode())
                            .isEqualTo("MIGRATION_MAPPING_FIELD_UNSUPPORTED");
                    assertThat(exception.getMessage()).contains("Passwords are not migrated");
                });
    }

    @Test
    void rejectsAnUnknownOrganizationField() {
        assertThatThrownBy(() -> MigrationMapping.parse("""
                {"users": {"username": "login"}, "organizations": {"orgLevel": "level"}}
                """))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_MAPPING_FIELD_UNSUPPORTED"));
    }

    @Test
    void rejectsABlankSourceColumn() {
        assertThatThrownBy(() -> MigrationMapping.parse("""
                {"users": {"username": " "}}
                """))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_MAPPING_COLUMN_REQUIRED"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> MigrationMapping.parse("{"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("MIGRATION_MAPPING_INVALID"));
    }
}