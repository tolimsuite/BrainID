package cn.tolim.brainid.protocol.core.http.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.converter.GenericHttpMessageConverter;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.http.MockHttpOutputMessage;

class HttpMessageConvertersTest {

  private final GenericHttpMessageConverter<Object> converter =
      HttpMessageConverters.getJsonMessageConverter();

  @Test
  @SuppressWarnings("unchecked")
  void writesAndReadsJsonWithGenericType() throws Exception {
    ParameterizedTypeReference<Map<String, String>> type = new ParameterizedTypeReference<>() {};
    MockHttpOutputMessage output = new MockHttpOutputMessage();

    converter.write(Map.of("status", "ok"), type.getType(), MediaType.APPLICATION_JSON, output);

    assertThat(output.getBodyAsString()).contains("\"status\":\"ok\"");
    assertThat(output.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
    Map<String, String> result =
        (Map<String, String>)
            converter.read(type.getType(), null, new MockHttpInputMessage(output.getBodyAsBytes()));
    assertThat(result).containsEntry("status", "ok");
  }

  @Test
  void doesNotProvideXmlConverterWithoutJacksonXml() {
    assertThat(HttpMessageConverters.getXmlMessageConverter()).isNull();
  }
}
