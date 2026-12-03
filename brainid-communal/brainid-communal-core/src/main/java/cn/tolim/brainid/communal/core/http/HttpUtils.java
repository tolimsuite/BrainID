package cn.tolim.brainid.communal.core.http;

import org.apache.commons.lang3.ObjectUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

public class HttpUtils {

    public static String requestUrl(String param) {
        String url = param;
        if (param.indexOf("?") > -1) {
            url = param.substring(0, param.indexOf("?"));
        }
        return url;
    }

    public static String appendToUrl(String url, Map<String, String> parameterMap) {
        StringBuffer appendedUrl = new StringBuffer(url);
        if (ObjectUtils.isNotEmpty(parameterMap)) {
            for (Entry<String, String> entry : parameterMap.entrySet()) {
                appendedUrl.append((appendedUrl.indexOf("?") == -1) ? "?" : "&")
                        .append(entry.getKey()).append("=").append(entry.getValue());
            }
        }
        return appendedUrl.toString();
    }

    public static Map<String, String> queryStringToMap(String param) {
        String urlParam = param;
        Map<String, String> paramMap = new HashMap<String, String>();
        if (param.indexOf("?") > -1) {
            urlParam = param.substring(param.indexOf("?") + 1);
        }
        String[] params = urlParam.split("&");
        for (String keyValue : params) {
            String[] paramValue = keyValue.split("=");
            if (paramValue.length == 2) {
                paramMap.put(paramValue[0], paramValue[1]);
            }
        }
        return paramMap;
    }
}
