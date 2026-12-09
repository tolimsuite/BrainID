package cn.tolim.brainid.communal.geo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DistrictTest {

  @Test
  void resolvesProvinceNameWithSuffix() {
    assertThat(District.getProvinceCode("\u5317\u4eac\u5e02")).isEqualTo("110000");
    assertThat(District.getProvinceCode("\u5185\u8499\u53e4\u81ea\u6cbb\u533a"))
        .isEqualTo("150000");
  }

  @Test
  void resolvesCityNameWithSuffix() {
    assertThat(District.getCityCode("\u77f3\u5bb6\u5e84\u5e02")).isEqualTo("130100");
    assertThat(District.getCityCode("\u963f\u62c9\u5584\u76df")).isEqualTo("152900");
  }

  @Test
  void resolvesEnglishNameWhenPinyinMatches() {
    assertThat(District.getProvinceCode("Beijing")).isEqualTo("110000");
  }

  @Test
  void returnsNullForUnknownName() {
    assertThat(District.getProvinceCode("Unknown")).isNull();
  }
}
