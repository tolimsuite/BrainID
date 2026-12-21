package cn.tolim.brainid.portal.configuration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CasServiceUrlCacheTest {

  private final AppCasConfigRepository repository = mock(AppCasConfigRepository.class);
  private final CasServiceUrlCache cache = new CasServiceUrlCache(repository);

  @Test
  void collectsConfiguredServiceUrlsAndSkipsConfigsWithoutUrls() {
    AppCasConfigEntity withUrls = new AppCasConfigEntity();
    withUrls.setServiceUrls(new HashSet<>(Set.of("https://one.example.com", "https://two.example.com")));
    AppCasConfigEntity withoutUrls = new AppCasConfigEntity();
    AppCasConfigEntity withNulls = new AppCasConfigEntity();
    withNulls.setServiceUrls(new HashSet<>(Arrays.asList("https://three.example.com", null)));
    when(repository.findAll()).thenReturn(List.of(withUrls, withoutUrls, withNulls));

    assertThat(cache.allowedServiceUrls())
        .containsExactlyInAnyOrder(
            "https://one.example.com",
            "https://two.example.com",
            "https://three.example.com");
  }
}
