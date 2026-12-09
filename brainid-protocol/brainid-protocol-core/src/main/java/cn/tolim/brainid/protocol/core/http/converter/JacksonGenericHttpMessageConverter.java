package cn.tolim.brainid.protocol.core.http.converter;

import java.io.IOException;
import java.lang.reflect.Type;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.GenericHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;
import tools.jackson.databind.json.JsonMapper;

public class JacksonGenericHttpMessageConverter extends AbstractHttpMessageConverter<Object>
    implements GenericHttpMessageConverter<Object> {

  private final JsonMapper mapper = JsonMapper.builder().build();

  public JacksonGenericHttpMessageConverter() {
    super(MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));
  }

  @Override
  protected boolean supports(Class<?> clazz) {
    return true;
  }

  @Override
  protected Object readInternal(Class<?> clazz, HttpInputMessage inputMessage)
      throws IOException, HttpMessageNotReadableException {
    return mapper.readValue(inputMessage.getBody(), clazz);
  }

  @Override
  protected void writeInternal(Object object, HttpOutputMessage outputMessage)
      throws IOException, HttpMessageNotWritableException {
    mapper.writeValue(outputMessage.getBody(), object);
  }

  @Override
  public boolean canRead(Type type, Class<?> contextClass, MediaType mediaType) {
    return canRead(mediaType);
  }

  @Override
  public Object read(Type type, Class<?> contextClass, HttpInputMessage inputMessage)
      throws IOException, HttpMessageNotReadableException {
    return mapper.readValue(inputMessage.getBody(), mapper.getTypeFactory().constructType(type));
  }

  @Override
  public boolean canWrite(Type type, Class<?> clazz, MediaType mediaType) {
    return canWrite(mediaType);
  }

  @Override
  public void write(
      Object object, Type type, MediaType contentType, HttpOutputMessage outputMessage)
      throws IOException, HttpMessageNotWritableException {
    if (contentType != null && outputMessage.getHeaders().getContentType() == null) {
      outputMessage.getHeaders().setContentType(contentType);
    }
    mapper.writeValue(outputMessage.getBody(), object);
  }
}
