package cn.tolim.brainid.communal.core.pretty;

public class PrettyFactory {

    public static Pretty getJsonPretty() {
        return JsonPretty.getInstance();
    }

    public static Pretty getXmlPretty() {
        return XmlPretty.getInstance();
    }

    public static Pretty getSqlPretty() {
        return SqlPretty.getInstance();
    }

}
