package cn.tolim.brainid.communal.protocol.oauth20.common.util;

import java.util.Map;

public interface JsonParser {

    Map<String, Object> parseMap(String json);

    String formatMap(Map<String, ?> map);

}
