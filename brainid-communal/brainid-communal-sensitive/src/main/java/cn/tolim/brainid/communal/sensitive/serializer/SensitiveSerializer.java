package cn.tolim.brainid.communal.sensitive.serializer;

import cn.tolim.brainid.communal.sensitive.annotation.Sensitive;
import cn.tolim.brainid.communal.sensitive.mask.Masking;
import cn.tolim.brainid.communal.sensitive.mask.MaskType;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.ser.std.StdSerializer;

public final class SensitiveSerializer extends StdSerializer<Object> {

    private final MaskType maskType;

    // Jackson instantiates annotation-referenced serializers through a no-arg constructor before contextualization.
    public SensitiveSerializer() {
        super(Object.class);
        this.maskType = null;
    }

    private SensitiveSerializer(MaskType maskType) {
        super(Object.class);
        this.maskType = maskType;
    }

    @Override
    public ValueSerializer<?> createContextual(SerializationContext context, BeanProperty property) {
        if (property == null) {
            return this;
        }
        Sensitive sensitive = property.getAnnotation(Sensitive.class);
        if (sensitive == null) {
            return this;
        }
        return new SensitiveSerializer(sensitive.value());
    }

    @Override
    public void serialize(Object value, JsonGenerator generator, SerializationContext context) throws JacksonException {
        if (maskType == null) {
            throw new IllegalStateException("SensitiveSerializer must be bound through a @Sensitive property");
        }
        if (value == null) {
            generator.writeNull();
            return;
        }
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException(
                    "SensitiveSerializer supports String values only, got " + value.getClass().getName());
        }
        generator.writeString(Masking.mask(maskType, text));
    }
}