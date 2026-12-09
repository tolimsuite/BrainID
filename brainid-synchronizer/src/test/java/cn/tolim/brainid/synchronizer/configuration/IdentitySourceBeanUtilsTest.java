package cn.tolim.brainid.synchronizer.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IdentitySourceBeanUtilsTest {

  @Test
  void buildsStableBeanNameFromId() {
    String beanName = IdentitySourceBeanUtils.getSourceBeanName("source-id");

    assertThat(beanName).startsWith("identitySourceBean_");
    assertThat(beanName).isEqualTo(IdentitySourceBeanUtils.getSourceBeanName("source-id"));
    assertThat(beanName).isNotEqualTo(IdentitySourceBeanUtils.getSourceBeanName("other-id"));
  }
}
