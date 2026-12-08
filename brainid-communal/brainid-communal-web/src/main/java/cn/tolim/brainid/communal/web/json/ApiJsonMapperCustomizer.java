package cn.tolim.brainid.communal.web.json;

import java.util.TimeZone;

import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;

public final class ApiJsonMapperCustomizer implements JsonMapperBuilderCustomizer {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    @Override
    public void customize(JsonMapper.Builder builder) {
        // JavaScript clients lose precision above 2^53, so 64-bit integers travel as JSON strings
        builder.addModule(longAsStringModule())
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .defaultTimeZone(UTC);
    }

    private static SimpleModule longAsStringModule() {
        SimpleModule module = new SimpleModule("api-long-as-string");
        module.addSerializer(Long.class, ToStringSerializer.instance);
        module.addSerializer(Long.TYPE, ToStringSerializer.instance);
        return module;
    }
}