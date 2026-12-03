package cn.tolim.brainid.oauth.interactive;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class OAuthDtoMapper {

    private final ObjectMapper objectMapper;

    public OAuthDtoMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T view(Object source, Class<T> type) {
        try {
            return objectMapper.convertValue(source, type);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to map " + source.getClass().getName()
                    + " to " + type.getName(), exception);
        }
    }
}
