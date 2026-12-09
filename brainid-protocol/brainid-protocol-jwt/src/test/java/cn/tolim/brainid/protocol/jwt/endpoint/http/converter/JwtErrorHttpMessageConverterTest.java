package cn.tolim.brainid.protocol.jwt.endpoint.http.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.http.MockHttpOutputMessage;

class JwtErrorHttpMessageConverterTest {

  private final JwtErrorHttpMessageConverter converter = new JwtErrorHttpMessageConverter();

  @Test
  void writesAndReadsJwtError() throws Exception {
    JwtError error = new JwtError("invalid_request", "Invalid request", "https://brainid.tolim.cn");
    MockHttpOutputMessage output = new MockHttpOutputMessage();

    converter.write(error, MediaType.APPLICATION_JSON, output);

    assertThat(output.getBodyAsString())
        .contains("\"error\":\"invalid_request\"")
        .contains("\"error_description\":\"Invalid request\"");
    JwtError result =
        converter.read(JwtError.class, new MockHttpInputMessage(output.getBodyAsBytes()));
    assertThat(result.getErrorCode()).isEqualTo("invalid_request");
    assertThat(result.getDescription()).isEqualTo("Invalid request");
    assertThat(result.getUri()).isEqualTo("https://brainid.tolim.cn");
  }
}
