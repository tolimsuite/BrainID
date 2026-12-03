package cn.tolim.brainid.communal.identity.scim.resources;

import cn.tolim.brainid.communal.core.pretty.JsonPretty;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;

public class ScimUserJsonString2ObjectTest {

    public static void main(String[] args) {

        String userJsonString = ReadJson2String.read("ScimUserJsonString.json");
        ScimUser u = JsonUtils.stringToObject(userJsonString, ScimUser.class);
        System.out.println(
                (new JsonPretty()).format(JsonUtils.toString(u)));
    }

}
