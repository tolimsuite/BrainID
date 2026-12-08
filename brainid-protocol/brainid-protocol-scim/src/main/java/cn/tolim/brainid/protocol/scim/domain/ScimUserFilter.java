package cn.tolim.brainid.protocol.scim.domain;

import java.util.Objects;

import cn.tolim.brainid.protocol.scim.error.ScimException;

public record ScimUserFilter(ScimUserAttribute attribute, ScimFilterOperator operator, String value) {

    public ScimUserFilter {
        Objects.requireNonNull(attribute, "attribute must not be null");
        Objects.requireNonNull(operator, "operator must not be null");
        if (value == null || value.isEmpty()) {
            throw ScimException.invalidFilter("filter value must not be empty");
        }
        switch (attribute) {
            case ID, USER_NAME, EXTERNAL_ID ->
                    requireOperator(operator, ScimFilterOperator.EQ, attribute);
            case ACTIVE -> {
                requireOperator(operator, ScimFilterOperator.EQ, attribute);
                if (!"true".equals(value) && !"false".equals(value)) {
                    throw ScimException.invalidFilter(
                            "active accepts only true or false but was \"" + value + "\"");
                }
            }
            case DISPLAY_NAME -> {
                if (operator != ScimFilterOperator.EQ && operator != ScimFilterOperator.CO) {
                    throw ScimException.invalidFilter(
                            "displayName supports only eq and co but was " + operator.operatorName());
                }
            }
        }
    }

    private static void requireOperator(
            ScimFilterOperator actual, ScimFilterOperator supported, ScimUserAttribute attribute) {
        if (actual != supported) {
            throw ScimException.invalidFilter(
                    attribute.attributeName() + " supports only " + supported.operatorName()
                            + " but was " + actual.operatorName());
        }
    }
}