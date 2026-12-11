package cn.tolim.brainid.identitysource.feishu;

import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.APP_ACCESS_TOKEN_URL;

import cn.tolim.brainid.identitysource.core.IdentitySourceConfigValidator;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.core.exception.InvalidClientConfigException;
import cn.tolim.brainid.identitysource.feishu.domain.request.GetAccessTokenRequest;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetAccessTokenResponse;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

@Slf4j
public class FeiShuConfigValidator implements IdentitySourceConfigValidator<FeiShuConfig> {

  private final RestClient restClient = RestClient.create();

  @Override
  public Boolean validate(FeiShuConfig config) throws InvalidClientConfigException {
    try {
      ValidationHelp.ValidationResult<FeiShuConfig> validationResult =
          ValidationHelp.validateEntity(config);
      if (validationResult.isHasErrors()) {
        log.error(
            Messages.get(
                "log.identity_source.feishu.validation_failed", validationResult.getMessage()));
        throw new ConstraintViolationException(validationResult.getConstraintViolations());
      }

      GetAccessTokenRequest request =
          new GetAccessTokenRequest(config.getAppId(), config.getAppSecret());
      GetAccessTokenResponse response = postToken(request);
      if (response.getCode() != 0) {
        throw new ApiCallException(response.getMsg());
      }
      return true;
    } catch (Exception exception) {
      log.error(Messages.get("log.identity_source.feishu.validation_error"), exception);
      throw new ApiCallException(exception.getMessage());
    }
  }

  private GetAccessTokenResponse postToken(Object request) {
    return restClient
        .post()
        .uri(APP_ACCESS_TOKEN_URL)
        .contentType(MediaType.APPLICATION_JSON)
        .body(request)
        .retrieve()
        .body(GetAccessTokenResponse.class);
  }
}
