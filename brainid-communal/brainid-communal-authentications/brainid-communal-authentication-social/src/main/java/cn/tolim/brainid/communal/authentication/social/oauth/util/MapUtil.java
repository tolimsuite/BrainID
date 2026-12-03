package cn.tolim.brainid.communal.authentication.social.oauth.util;

import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpUrlEncoding;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public final class MapUtil {

    private MapUtil() {
    }

    public static <K, V> void forEach(Map<K, V> map, BiConsumer<? super K, ? super V> action) {
        if (map == null || map.isEmpty()) {
            return;
        }
        for (Map.Entry<K, V> entry : map.entrySet()) {
            action.accept(entry.getKey(), entry.getValue());
        }
    }

    public static String parseMapToString(Map<String, String> params, boolean encode) {
        if (params == null || params.isEmpty()) {
            return "";
        }
        List<String> pairs = new ArrayList<>(params.size());
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String value = entry.getValue();
            pairs.add(entry.getKey() + "=" + (value == null ? "" : encode ? HttpUrlEncoding.encode(value) : value));
        }
        return String.join("&", pairs);
    }
}
