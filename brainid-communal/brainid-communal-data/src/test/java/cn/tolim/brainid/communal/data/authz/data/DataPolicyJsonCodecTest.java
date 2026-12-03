package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataPolicyJsonCodecTest {

    private final DataPolicyJsonCodec codec = new DataPolicyJsonCodec();

    @Test
    void roundTripsConditionsRowFilterAndColumnMasks() {
        List<PolicyCondition> conditions = List.of(new PolicyCondition(
                PolicyConditionSource.SUBJECT,
                "departmentId",
                FilterOperator.EQ,
                List.of(AttributeValue.of("d-1"))));
        RowFilterNode rowFilter = RowFilterNode.all(List.of(
                RowFilterNode.condition(
                        "classification",
                        FilterOperator.IN,
                        List.of(AttributeValue.of("public"), AttributeValue.of("internal"))),
                RowFilterNode.any(List.of(
                        RowFilterNode.condition(
                                "owner_id",
                                FilterOperator.EQ,
                                List.of(AttributeValue.of("u-1")))))));
        List<ColumnMask> masks = List.of(
                new ColumnMask("phone", ColumnMaskStrategy.PARTIAL, 3, 4, "*"),
                new ColumnMask("email", ColumnMaskStrategy.MASK, null, null, "***"));

        String conditionsJson = codec.writeConditions(conditions);
        String rowFilterJson = codec.writeRowFilter(rowFilter);
        String masksJson = codec.writeColumnMasks(masks);

        assertThat(codec.readConditions(conditionsJson)).isEqualTo(conditions);
        assertThat(codec.readRowFilter(rowFilterJson)).isEqualTo(rowFilter);
        assertThat(codec.readColumnMasks(masksJson)).isEqualTo(masks);
    }

    @Test
    void rejectsUnknownJsonFields() {
        assertThatThrownBy(() -> codec.readConditions("""
                [{"source":"SUBJECT","field":"userId","op":"EQ",
                  "values":[{"type":"STRING","value":"u-1"}],"extra":true}]
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conditions");

        assertThatThrownBy(() -> codec.readRowFilter("""
                {"all":[],"extra":true}
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rowFilter");
    }

    @Test
    void validatesConditionsScopeRowFilterActionsAndMasks() {
        List<PolicyCondition> conditions = List.of(new PolicyCondition(
                PolicyConditionSource.SUBJECT,
                "secret",
                FilterOperator.EQ,
                List.of(AttributeValue.of("x"))));
        List<ColumnMask> masks = List.of(
                new ColumnMask("phone", ColumnMaskStrategy.PARTIAL, null, 4, "*"),
                new ColumnMask("phone", ColumnMaskStrategy.HIDE, null, null, null));

        List<PolicyValidationError> errors = codec.validate(
                "Read!",
                DataScope.CUSTOM,
                conditions,
                null,
                masks);

        assertThat(errors)
                .extracting(PolicyValidationError::field)
                .contains(
                        "action",
                        "rowFilter",
                        "conditions[0].field",
                        "columnMasks[0].keepPrefix",
                        "columnMasks[1].column");
    }

    @Test
    void acceptsValidDsl() {
        List<PolicyCondition> conditions = List.of(new PolicyCondition(
                PolicyConditionSource.RESOURCE,
                "resource.classification",
                FilterOperator.IN,
                List.of(AttributeValue.of("public"))));
        RowFilterNode rowFilter = RowFilterNode.condition(
                "department_id",
                FilterOperator.EQ,
                List.of(AttributeValue.of("d-1")));
        List<ColumnMask> masks = List.of(
                new ColumnMask("phone", ColumnMaskStrategy.PARTIAL, 3, 4, "*"));

        assertThat(codec.validate(
                "*", DataScope.CUSTOM, conditions, rowFilter, masks)).isEmpty();
    }

    @Test
    void rejectsMoreThanTwoThousandValues() {
        StringBuilder values = new StringBuilder();
        for (int index = 0; index < 2001; index++) {
            if (index > 0) {
                values.append(',');
            }
            values.append("{\"type\":\"STRING\",\"value\":\"u-1\"}");
        }
        String json = """
                [{"source":"SUBJECT","field":"userId","op":"IN","values":[%s]}]
                """.formatted(values);

        assertThatThrownBy(() -> codec.readConditions(json))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("conditions");
    }
}
