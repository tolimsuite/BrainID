package cn.tolim.brainid.identitysource.dingtalk;

import cn.tolim.brainid.identitysource.core.IdentitySourceConfigValidator;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.dingtalk.client.AbstractDingTalkClient;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import com.aliyun.dingtalkcontact_1_0.models.GetOrgAuthInfoHeaders;
import com.aliyun.dingtalkcontact_1_0.models.GetOrgAuthInfoRequest;
import com.aliyun.dingtalkoauth2_1_0.Client;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenRequest;
import com.aliyun.dingtalkoauth2_1_0.models.GetAccessTokenResponse;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teautil.models.RuntimeOptions;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

@Slf4j
public class DingTalkConfigValidator implements IdentitySourceConfigValidator<DingTalkConfig> {
  public static final String ACCESS_TOKEN_PERMISSION_DENIED =
      "Forbidden.AccessDenied.AccessTokenPermissionDenied";

  @Override
  public Boolean validate(DingTalkConfig config) {
    try {
      ValidationHelp.ValidationResult<DingTalkConfig> validationResult =
          ValidationHelp.validateEntity(config);
      if (validationResult.isHasErrors()) {
        log.error(
            Messages.get(
                "log.identity_source.dingtalk.validation_failed", validationResult.getMessage()));
        throw new ConstraintViolationException(validationResult.getConstraintViolations());
      }

      Client client = AbstractDingTalkClient.createClient();
      GetAccessTokenRequest request =
          new GetAccessTokenRequest()
              .setAppKey(config.getAppKey())
              .setAppSecret(config.getAppSecret());
      GetAccessTokenResponse accessToken = client.getAccessToken(request);

      if (StringUtils.isNotBlank(config.getCorpId())) {
        GetOrgAuthInfoHeaders getOrgAuthInfoHeaders = new GetOrgAuthInfoHeaders();
        getOrgAuthInfoHeaders.xAcsDingtalkAccessToken = accessToken.body.getAccessToken();
        GetOrgAuthInfoRequest getOrgAuthInfoRequest =
            new GetOrgAuthInfoRequest().setTargetCorpId(config.getCorpId());
        getDingTalkContact()
            .getOrgAuthInfoWithOptions(
                getOrgAuthInfoRequest, getOrgAuthInfoHeaders, new RuntimeOptions());
      }
      return true;
    } catch (TeaException err) {
      if (!com.aliyun.teautil.Common.empty(err.code)
          && !com.aliyun.teautil.Common.empty(err.message)) {

        log.error(
            Messages.get(
                "log.identity_source.dingtalk.validation_error", err.getCode(), err.getMessage()));
        throw new ApiCallException(err.getMessage());
      }
    } catch (Exception exception) {
      TeaException err = new TeaException(exception.getMessage(), exception);
      if (!com.aliyun.teautil.Common.empty(err.code)
          && !com.aliyun.teautil.Common.empty(err.message)) {

        log.error(
            Messages.get(
                "log.identity_source.dingtalk.validation_error", err.getCode(), err.getMessage()));
        throw new ApiCallException(err.getMessage());
      }
    }
    return false;
  }

  public static com.aliyun.dingtalkcontact_1_0.Client getDingTalkContact() throws Exception {
    Config config = new Config();
    config.protocol = "https";
    config.regionId = "central";
    return new com.aliyun.dingtalkcontact_1_0.Client(config);
  }
}
