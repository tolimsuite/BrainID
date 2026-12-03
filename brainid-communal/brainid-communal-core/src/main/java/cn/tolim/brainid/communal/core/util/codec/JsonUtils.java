package cn.tolim.brainid.communal.core.util.codec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.text.SimpleDateFormat;


public class JsonUtils {
    private static final Logger logger = LoggerFactory.getLogger(JsonUtils.class);

    public static Object stringToObject(String json, Object bean) {
        try {
            bean = (new ObjectMapper()).readValue(json, bean.getClass());
        } catch (Exception e) {
            logger.error("Exception readValue", e);
        }
        return bean;
    }

    public static Object stringToObject(String json, Object bean, String dateFormat) {
        try {
            JsonMapper mapper = JsonMapper.builder()
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                    .defaultDateFormat(new SimpleDateFormat(dateFormat))
                    .build();
            bean = mapper.readValue(json, bean.getClass());
        } catch (Exception e) {
            logger.error("Exception DateFormat readValue", e);
        }
        return bean;
    }

    public static <T> T stringToObject(String json, Class<T> cls) {
        T bean = null;
        try {
            JsonMapper mapper = JsonMapper.builder()
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                    .build();
            bean = mapper.readValue(json, cls);
        } catch (Exception e) {
            logger.error("Exception Class readValue", e);
        }
        return bean;
    }

    public static <T> T stringToObject(String json, Class<T> cls, String dateFormat) {
        T bean = null;
        try {
            JsonMapper mapper = JsonMapper.builder()
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                    .defaultDateFormat(new SimpleDateFormat(dateFormat))
                    .build();
            bean = mapper.readValue(json, cls);
        } catch (Exception e) {
            logger.error("Exception DateFormat readValue", e);
        }
        return bean;
    }


    public static String toString(Object bean) {
        String json = "";
        try {
            json = (new ObjectMapper()).writeValueAsString(bean);
        } catch (Exception e) {
            logger.error("Exception writeValueAsString", e);
        }
        return json;
    }

}
