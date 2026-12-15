package cn.tolim.brainid.application.cas.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.cas.pojo.AppCasSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AppCasConfigConverterTest {

  @Test
  void mapsSaveParamToEntity() {
    AppCasSaveConfigParam param = new AppCasSaveConfigParam();
    param.setServiceUrls(Set.of("https://app.example.com/cas"));
    param.setTicketTimeToLive(90);
    param.setPgtTimeToLive(3600);

    AppCasConfigEntity entity =
        new AppCasConfigConverter().appCasSaveConfigParamToEntity(param);

    assertThat(entity.getServiceUrls()).containsExactly("https://app.example.com/cas");
    assertThat(entity.getTicketTimeToLive()).isEqualTo(Duration.ofSeconds(90));
    assertThat(entity.getPgtTimeToLive()).isEqualTo(Duration.ofSeconds(3600));
  }
}
