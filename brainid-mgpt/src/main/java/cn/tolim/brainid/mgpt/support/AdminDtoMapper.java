package cn.tolim.brainid.mgpt.support;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class AdminDtoMapper {

    private final ObjectMapper objectMapper;

    public AdminDtoMapper(@Qualifier("adminCompatibilityMapper") ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T view(Object source, Class<T> targetType) {
        try {
            return objectMapper.convertValue(source, targetType);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to map "
                    + source.getClass().getName() + " to " + targetType.getName(), exception);
        }
    }

    public <T> T entity(Object source, Class<T> targetType) {
        try {
            return objectMapper.convertValue(source, targetType);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to map "
                    + source.getClass().getName() + " to " + targetType.getName(), exception);
        }
    }
}
