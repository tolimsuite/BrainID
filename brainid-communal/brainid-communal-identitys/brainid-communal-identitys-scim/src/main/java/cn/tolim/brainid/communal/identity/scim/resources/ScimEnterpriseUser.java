package cn.tolim.brainid.communal.identity.scim.resources;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.HashSet;

public class ScimEnterpriseUser extends ScimUser {
    public static final String SCHEMA = "urn:ietf:params:scim:schemas:extension:enterprise:2.0:User";
    private static final long serialVersionUID = 3212312511630459427L;
    @JsonProperty(SCHEMA)
    ScimEnterprise enterprise;

    public ScimEnterpriseUser() {
        schemas = new HashSet<String>();
        schemas.add(ScimUser.SCHEMA);
        schemas.add(SCHEMA);
    }

    @Override
    public ScimEnterprise getEnterprise() {
        return enterprise;
    }

    @Override
    public void setEnterprise(ScimEnterprise enterprise) {
        this.enterprise = enterprise;
    }


}
