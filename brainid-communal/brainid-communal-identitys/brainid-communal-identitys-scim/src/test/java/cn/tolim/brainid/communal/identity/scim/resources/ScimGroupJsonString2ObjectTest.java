package cn.tolim.brainid.communal.identity.scim.resources;

import cn.tolim.brainid.communal.core.pretty.JsonPretty;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;

public class ScimGroupJsonString2ObjectTest {
    public static void main(String[] args) {
        String userJsonString = ReadJson2String.read("ScimGroupJsonString.json");
        ScimGroup g = JsonUtils.stringToObject(userJsonString, ScimGroup.class);


        System.out.println(
                (new JsonPretty()).format(JsonUtils.toString(g)));
    }
}
