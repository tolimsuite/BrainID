package cn.tolim.brainid.core.security;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.AesUtils;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping
public class PublicSecretEndpoint {

  public static final String PUBLIC_SECRET_PATH = BrainIdConstants.API_PATH + "/public_secret";

  @GetMapping(PUBLIC_SECRET_PATH)
  public ApiRestResult<PublicSecretResult> getPublicSecret(
      @RequestParam(value = "type", required = false)
          @NotNull(message = "{validation.core.secret.type_required}")
          SecretType type) {

    String key = AesUtils.generateKey();

    ServletContextService.getSession().setAttribute(type.getKey(), key);
    return ApiRestResult.ok(PublicSecretResult.builder().secret(key).build());
  }

  @Data
  @Builder
  public static class PublicSecretResult implements Serializable {

    @Serial private static final long serialVersionUID = 1868620270063512851L;

    private String secret;
  }
}
