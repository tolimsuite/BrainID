package cn.tolim.brainid.support.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PhoneUtilsTest {

  @Test
  void validatesMainlandMobileNumber() {
    assertThat(PhoneUtils.isPhoneValidate("13800138000")).isTrue();
  }

  @Test
  void rejectsInvalidPhoneNumber() {
    assertThat(PhoneUtils.isPhoneValidate("12345")).isFalse();
  }

  @Test
  void rejectsBlankPhoneNumber() {
    assertThat(PhoneUtils.isPhoneValidate(" ")).isFalse();
    assertThat(PhoneUtils.isPhoneValidate(null)).isFalse();
  }
}
