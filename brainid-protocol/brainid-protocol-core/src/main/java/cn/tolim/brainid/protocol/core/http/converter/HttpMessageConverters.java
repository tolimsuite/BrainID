package cn.tolim.brainid.protocol.core.http.converter;

import org.springframework.http.converter.GenericHttpMessageConverter;

public final class HttpMessageConverters {

  private HttpMessageConverters() {}

  public static GenericHttpMessageConverter<Object> getJsonMessageConverter() {
    return new JacksonGenericHttpMessageConverter();
  }

  public static GenericHttpMessageConverter<Object> getXmlMessageConverter() {
    return null;
  }
}
