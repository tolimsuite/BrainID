package cn.tolim.brainid.support.web.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.enums.SecretType;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.converter.Converter;

class EnumConverterFactoryTest {

  private final EnumConverterFactory factory = new EnumConverterFactory();

  @Test
  void convertsAnnotatedEnumFromCode() {
    Converter<String, SecretType> converter = factory.getConverter(SecretType.class);

    assertThat(converter.convert("login")).isEqualTo(SecretType.LOGIN);
    assertThat(converter.convert("encrypt")).isEqualTo(SecretType.ENCRYPT);
  }

  @Test
  void returnsNullForUnknownAnnotatedEnumCode() {
    Converter<String, SecretType> converter = factory.getConverter(SecretType.class);

    assertThat(converter.convert("unknown")).isNull();
  }

  @Test
  void convertsPlainEnumFromName() {
    Converter<String, Plain> converter = factory.getConverter(Plain.class);

    assertThat(converter.convert("FIRST")).isEqualTo(Plain.FIRST);
  }

  @Test
  void rejectsPlainEnumNameWithWrongCase() {
    Converter<String, Plain> converter = factory.getConverter(Plain.class);

    assertThatThrownBy(() -> converter.convert("first"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private enum Plain {
    FIRST,
    SECOND
  }
}
