package cn.tolim.brainid.communal.identity.scim.resources;

import cn.tolim.brainid.communal.core.pretty.JsonPretty;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;

public class ScimEnterpriseUserJsonString2ObjectTest {

    public static void main(String[] args) {

        String userJsonString = ReadJson2String.read("ScimEnterpriseUserJsonString.json");
        ScimEnterpriseUser u = JsonUtils.stringToObject(userJsonString, ScimEnterpriseUser.class);

        System.out.println(
                (new JsonPretty()).format(JsonUtils.toString(u)));
        System.out.println(u.getEnterprise().getCostCenter());
    }

}
