package cn.tolim.brainid.application.core;

import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import lombok.NonNull;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
public class AbstractProtocolConfig implements Serializable {

  @Serial private static final long serialVersionUID = 7006674647924828758L;

  @NonNull private String appId;

  @NonNull private String appName;

  @NonNull private String clientId;

  @NonNull private String clientSecret;

  @NonNull private String appCode;

  @NonNull private String appTemplate;
}
