package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyAdapterValidatorTest {

    @Test
    void acceptsTheDatabaseAdapterForThePolicyTable() {
        PolicyAdapterValidator.PolicyAdapterTarget target =
                PolicyAdapterValidator.validate(" Database ", " brainid_policy ");

        assertThat(target.type()).isEqualTo("database");
        assertThat(target.tableName()).isEqualTo("brainid_policy");
    }

    @Test
    void rejectsUnsupportedAdapterTypes() {
        assertThatThrownBy(() -> PolicyAdapterValidator.validate("file", "brainid_policy"))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_ADAPTER_TYPE_INVALID");
                    assertThat(exception.getMessage()).contains("database");
                });
    }

    @Test
    void rejectsTablesOutsideTheAllowedList() {
        assertThatThrownBy(() -> PolicyAdapterValidator.validate("database", "brainid_userinfo"))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_ADAPTER_TABLE_INVALID");
                    assertThat(exception.getMessage()).contains("brainid_policy");
                });
    }

    @Test
    void rejectsTablesWithoutTheBrainidPrefix() {
        assertThatThrownBy(() -> PolicyAdapterValidator.validate("database", "public.policy"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_TABLE_INVALID"));
    }
}