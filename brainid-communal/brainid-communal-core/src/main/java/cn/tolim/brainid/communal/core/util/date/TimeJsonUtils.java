package cn.tolim.brainid.communal.core.util.date;

import cn.tolim.brainid.communal.core.adapter.LocalDateTimeAdapter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.time.LocalDateTime;

public class TimeJsonUtils {
    public static <T> T gsonStringToObject(String json, Class<T> cls) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                .create();
        return gson.fromJson(json, cls);
    }

    public static String gsonToString(Object bean) {
        String json = "";
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                .create();
        json = gson.toJson(bean);

        return json;
    }
}
