package cn.tolim.brainid.protocol.scim.domain;

import java.util.Objects;

import cn.tolim.brainid.protocol.scim.error.ScimException;

public record ScimGroupFilter(ScimGroupAttribute attribute, ScimFilterOperator operator, String value) {

    public ScimGroupFilter {
        Objects.requireNonNull(attribute, "attribute must not be null");
        Objects.requireNonNull(operator, "operator must not be null");
        if (value == null || value.isEmpty()) {
            throw ScimException.invalidFilter("filter value must not be empty");
        }
        if (attribute == ScimGroupAttribute.ID) {
            if (operator != ScimFilterOperator.EQ) {
                throw ScimException.invalidFilter(
                        "id supports only eq but was " + operator.operatorName());
            }
        } else if (operator != ScimFilterOperator.EQ && operator != ScimFilterOperator.CO) {
            throw ScimException.invalidFilter(
                    attribute.attributeName() + " supports only eq and co but was " + operator.operatorName());
        }
    }
}