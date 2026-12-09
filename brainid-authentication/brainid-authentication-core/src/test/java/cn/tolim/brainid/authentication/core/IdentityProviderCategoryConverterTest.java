package cn.tolim.brainid.authentication.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IdentityProviderCategoryConverterTest {

  private final IdentityProviderCategoryConverter converter =
      new IdentityProviderCategoryConverter();

  @Test
  void convertsCategoryToDatabaseColumn() {
    assertThat(converter.convertToDatabaseColumn(IdentityProviderCategory.social))
        .isEqualTo("social");
  }

  @Test
  void returnsNullForNullCategory() {
    assertThat(converter.convertToDatabaseColumn(null)).isNull();
  }

  @Test
  void convertsDatabaseColumnToCategory() {
    assertThat(converter.convertToEntityAttribute("enterprise"))
        .isEqualTo(IdentityProviderCategory.enterprise);
  }

  @Test
  void rejectsUnknownCategory() {
    assertThatThrownBy(() -> converter.convertToEntityAttribute("unknown"))
        .isInstanceOf(NullPointerException.class);
  }
}
