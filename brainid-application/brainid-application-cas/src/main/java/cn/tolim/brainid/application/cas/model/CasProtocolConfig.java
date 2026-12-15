package cn.tolim.brainid.application.cas.model;

import cn.tolim.brainid.application.core.AbstractProtocolConfig;
import java.io.Serial;
import java.time.Duration;
import java.util.Set;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.SuperBuilder;
import org.springframework.util.CollectionUtils;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
public class CasProtocolConfig extends AbstractProtocolConfig {

  @Serial private static final long serialVersionUID = -3671812647788723766L;

  private Set<String> serviceUrls;

  private Duration ticketTimeToLive;

  private Duration pgtTimeToLive;

  private Boolean configured;

  public Set<String> getServiceUrls() {
    return CollectionUtils.isEmpty(serviceUrls) ? Set.of() : serviceUrls;
  }
}
