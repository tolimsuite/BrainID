package cn.tolim.brainid.communal.core.pretty;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class JsonPretty implements Pretty {

    private static final Logger _logger = LoggerFactory.getLogger(JsonPretty.class);

    static JsonPretty instance;

    public JsonPretty() {

    }

    public static JsonPretty getInstance() {
        if (null == instance) {
            synchronized (JsonPretty.class) {
                if (instance == null) {
                    instance = new JsonPretty();
                }
            }
        }
        return instance;
    }

    public String jacksonFormat(Object bean) {
        try {
            return (new ObjectMapper())
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(bean);
        } catch (IOException e) {
            _logger.error("Failed to serialize bean to JSON: {}", bean.getClass().getName(), e);
            throw new IllegalStateException("Failed to serialize bean to JSON: " + bean.getClass().getName(), e);
        }
    }

    public String format(Object bean) {
        Gson gson = new GsonBuilder()
                .setPrettyPrinting()
                .create();
        String json = gson.toJson(bean);
        return json;
    }

    public String format(Object bean, boolean htmlEscaping) {
        if (!htmlEscaping) {
            return format(bean);
        }

        Gson gson = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create();
        String json = gson.toJson(bean);
        return json;
    }

    public String formatln(Object bean) {
        return LINE_BREAK + format(bean);
    }

    @Override
    public String format(String jsonString) {
        return format(JsonParser.parseString(jsonString));
    }

    @Override
    public String formatln(String source) {
        return LINE_BREAK + format(source);
    }

}
