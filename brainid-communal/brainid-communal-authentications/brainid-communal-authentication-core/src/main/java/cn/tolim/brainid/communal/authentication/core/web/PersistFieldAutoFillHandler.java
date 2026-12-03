package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import org.apache.ibatis.reflection.MetaObject;
import cn.tolim.brainid.communal.data.jpa.handler.FieldAutoFillHandler;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class PersistFieldAutoFillHandler extends FieldAutoFillHandler {

    @Override
    public void insertFill(MetaObject metaObject) {

        SignPrincipal principal = getPrincipal();
        if (principal != null) {
            this.setFieldValue(metaObject, "instId", principal.getInstId());
            this.setFieldValue(metaObject, "createdBy", principal.getUserId());
        }
        this.setFieldValue(metaObject, "createdDate", new Date());

    }

    @Override
    public void updateFill(MetaObject metaObject) {
        SignPrincipal principal = getPrincipal();
        if (principal != null) {
            this.setFieldValue(metaObject, "modifiedBy", principal.getUserId());
        }
        this.setFieldValue(metaObject, "modifiedDate", new Date());
    }

    SignPrincipal getPrincipal() {
        SignPrincipal principal = null;
        try {
            principal = AuthorizationUtils.getPrincipal();
        } catch (Exception e) {
        }
        return principal;
    }

}
