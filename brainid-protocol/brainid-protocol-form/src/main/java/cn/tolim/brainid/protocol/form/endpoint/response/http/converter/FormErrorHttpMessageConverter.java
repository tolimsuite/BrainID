package cn.tolim.brainid.protocol.form.endpoint.response.http.converter;

import cn.tolim.brainid.protocol.core.http.converter.HttpMessageConverters;
import cn.tolim.brainid.protocol.form.endpoint.FormParameterNames;
import cn.tolim.brainid.protocol.form.exception.FormError;
import cn.tolim.brainid.support.i18n.Messages;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.collections4.MapUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.*;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public class FormErrorHttpMessageConverter extends AbstractHttpMessageConverter<FormError> {

  private static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;

  private static final ParameterizedTypeReference<Map<String, Object>> STRING_OBJECT_MAP =
      new ParameterizedTypeReference<>() {};

  private final GenericHttpMessageConverter<Object> jsonMessageConverter =
      HttpMessageConverters.getJsonMessageConverter();

  protected Converter<Map<String, String>, FormError> errorConverter = new FormErrorConverter();

  protected Converter<FormError, Map<String, String>> errorParametersConverter =
      new FormErrorParametersConverter();

  public FormErrorHttpMessageConverter() {
    super(DEFAULT_CHARSET, MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));
  }

  @Override
  protected boolean supports(@NonNull Class<?> clazz) {
    return FormError.class.isAssignableFrom(clazz);
  }

  @Override
  @SuppressWarnings("unchecked")
  protected FormError readInternal(
      @NonNull Class<? extends FormError> clazz, @NonNull HttpInputMessage inputMessage)
      throws HttpMessageNotReadableException {
    try {
      Map<String, Object> errorParameters =
          (Map<String, Object>)
              this.jsonMessageConverter.read(STRING_OBJECT_MAP.getType(), null, inputMessage);
      return this.errorConverter.convert(
          errorParameters.entrySet().stream()
              .collect(
                  Collectors.toMap(Map.Entry::getKey, entry -> String.valueOf(entry.getValue()))));
    } catch (Exception ex) {
      throw new HttpMessageNotReadableException(
          Messages.get("error.protocol.form.error_read_failed", ex.getMessage()),
          ex,
          inputMessage);
    }
  }

  @Override
  protected void writeInternal(
      @NonNull FormError formError, @NonNull HttpOutputMessage outputMessage)
      throws HttpMessageNotWritableException {
    try {
      Map<String, String> errorParameters = this.errorParametersConverter.convert(formError);
      if (MapUtils.isNotEmpty(errorParameters)) {
        this.jsonMessageConverter.write(
            errorParameters,
            STRING_OBJECT_MAP.getType(),
            MediaType.APPLICATION_JSON,
            outputMessage);
      }
    } catch (Exception ex) {
      throw new HttpMessageNotWritableException(
          Messages.get("error.protocol.form.error_write_failed", ex.getMessage()), ex);
    }
  }

  public final void setErrorConverter(Converter<Map<String, String>, FormError> errorConverter) {
    Assert.notNull(errorConverter, "errorConverter cannot be null");
    this.errorConverter = errorConverter;
  }

  public final void setErrorParametersConverter(
      Converter<FormError, Map<String, String>> errorParametersConverter) {
    Assert.notNull(errorParametersConverter, "errorParametersConverter cannot be null");
    this.errorParametersConverter = errorParametersConverter;
  }

  private static class FormErrorConverter implements Converter<Map<String, String>, FormError> {

    @Override
    public FormError convert(Map<String, String> parameters) {
      String errorCode = parameters.get(FormParameterNames.ERROR);
      String errorDescription = parameters.get(FormParameterNames.ERROR_DESCRIPTION);
      String errorUri = parameters.get(FormParameterNames.ERROR_URI);
      return new FormError(errorCode, errorDescription, errorUri);
    }
  }

  private static class FormErrorParametersConverter
      implements Converter<FormError, Map<String, String>> {

    @Override
    public Map<String, String> convert(@NonNull FormError formError) {
      Map<String, String> parameters = new HashMap<>();
      parameters.put(FormParameterNames.ERROR, formError.getErrorCode());
      if (StringUtils.hasText(formError.getDescription())) {
        parameters.put(FormParameterNames.ERROR_DESCRIPTION, formError.getDescription());
      }
      if (StringUtils.hasText(formError.getUri())) {
        parameters.put(FormParameterNames.ERROR_URI, formError.getUri());
      }
      return parameters;
    }
  }
}
