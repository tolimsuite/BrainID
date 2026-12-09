package cn.tolim.brainid.protocol.form.endpoint.response.http.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.protocol.form.exception.FormError;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.http.MockHttpOutputMessage;

class FormErrorHttpMessageConverterTest {

  private final FormErrorHttpMessageConverter converter = new FormErrorHttpMessageConverter();

  @Test
  void writesAndReadsFormError() throws Exception {
    FormError error =
        new FormError("invalid_request", "Invalid request", "https://brainid.tolim.cn");
    MockHttpOutputMessage output = new MockHttpOutputMessage();

    converter.write(error, MediaType.APPLICATION_JSON, output);

    assertThat(output.getBodyAsString())
        .contains("\"error\":\"invalid_request\"")
        .contains("\"error_description\":\"Invalid request\"");
    FormError result =
        converter.read(FormError.class, new MockHttpInputMessage(output.getBodyAsBytes()));
    assertThat(result.getErrorCode()).isEqualTo("invalid_request");
    assertThat(result.getDescription()).isEqualTo("Invalid request");
    assertThat(result.getUri()).isEqualTo("https://brainid.tolim.cn");
  }
}
