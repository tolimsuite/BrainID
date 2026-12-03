package cn.tolim.brainid.communal.data.jpa.handler;

import org.apache.ibatis.reflection.MetaObject;

public abstract class FieldAutoFillHandler {

    public abstract void insertFill(MetaObject metaObject);

    public abstract void updateFill(MetaObject metaObject);

    protected FieldAutoFillHandler setFieldValue(MetaObject metaObject, String field, Object value) {
        if (value != null && metaObject.hasSetter(field)) {
            metaObject.setValue(field, value);
        }
        return this;
    }

    protected Object getFieldValue(MetaObject metaObject, String field) {
        if (metaObject.hasGetter(field)) {
            return metaObject.getValue(field);
        }
        throw new IllegalArgumentException("Unknown entity field: " + field);
    }
}
