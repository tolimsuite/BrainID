package cn.tolim.brainid.openapi.authorization;

import static cn.tolim.brainid.openapi.constant.OpenApiStatus.*;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.ACCESS_TOKEN_EXPIRES_IN;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.AUTH_PATH;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.keygen.StringKeyGenerator;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Access credentials")
@RestController
@RequestMapping(value = AUTH_PATH)
public class AuthorizationEndpoint {
  private final Logger logger = LoggerFactory.getLogger(AuthorizationEndpoint.class);

  @Operation(summary = "Get access token")
  @PostMapping(
      value = "/access_token",
      consumes = {MediaType.APPLICATION_JSON_VALUE})
  public GetAccessTokenResponse getAccessToken(
      @RequestBody(required = false) GetAccessTokenRequest request) {
    GetAccessTokenResponse response = new GetAccessTokenResponse();
    if (ObjectUtils.isEmpty(request)) {
      request = new GetAccessTokenRequest();
    }
    if (StringUtils.isBlank(request.getClientId())) {
      logger.error(
          "Client [{}] access_token request failed: client ID is blank", request.getClientId());
      response.setCode(INVALID_CLIENT_ID_OR_SECRET.getCode());
      response.setMsg(INVALID_CLIENT_ID_OR_SECRET.getDesc());
      return response;
    }
    if (StringUtils.isBlank(request.getClientSecret())) {
      logger.error(
          "Client ID [{}] access_token request failed, client secret is blank",
          request.getClientId());
      response.setCode(INVALID_CLIENT_ID_OR_SECRET.getCode());
      response.setMsg(INVALID_CLIENT_ID_OR_SECRET.getDesc());
      return response;
    }
    Optional<AppEntity> optionalApp = appRepository.findByClientId(request.getClientId());
    if (optionalApp.isEmpty()) {
      logger.error(
          "Client ID [{}] access_token request failed, application not found",
          request.getClientId());
      response.setCode(INVALID_CLIENT_ID_OR_SECRET.getCode());
      response.setMsg(INVALID_CLIENT_ID_OR_SECRET.getDesc());
      return response;
    }
    AppEntity app = optionalApp.get();

    byte[] suppliedSecret = request.getClientSecret().getBytes(StandardCharsets.UTF_8);
    byte[] storedSecret =
        app.getClientSecret() == null
            ? new byte[0]
            : app.getClientSecret().getBytes(StandardCharsets.UTF_8);
    if (!MessageDigest.isEqual(suppliedSecret, storedSecret)) {
      response.setCode(INVALID_CLIENT_ID_OR_SECRET.getCode());
      response.setMsg(INVALID_CLIENT_ID_OR_SECRET.getDesc());
      logger.error(
          "Client ID [{}] access_token request failed, invalid client secret",
          request.getClientId());
      return response;
    }
    if (!app.getEnabled()) {
      logger.error(
          "Client ID [{}] access_token request failed, application is disabled",
          request.getClientId());
      response.setCode(CLIENT_UNAUTHORIZED.getCode());
      response.setMsg(CLIENT_UNAUTHORIZED.getDesc());
      return response;
    }
    AccessToken accessToken = accessTokenStore.findByClientId(request.getClientId());
    response.setCode(OpenApiStatus.SUCCESS.getCode());
    response.setMsg(OpenApiStatus.SUCCESS.getDesc());

    if (!Objects.isNull(accessToken)) {
      response.setAccessToken(accessToken.getValue());
      response.setExpiresIn(ACCESS_TOKEN_EXPIRES_IN);
    } else {
      String key = accessTokenGenerator.generateKey();
      response.setAccessToken(key);
      response.setExpiresIn(ACCESS_TOKEN_EXPIRES_IN);

      accessTokenStore.save(
          new AccessToken(
              request.getClientId(), response.getAccessToken(), response.getExpiresIn()));
    }

    logger.info("Issued access token for client [{}]", request.getClientId());
    return response;
  }

  private final AppRepository appRepository;

  private final AccessTokenStore accessTokenStore;

  private final StringKeyGenerator accessTokenGenerator =
      new Base64StringKeyGenerator(Base64.getUrlEncoder().withoutPadding(), 96);

  public AuthorizationEndpoint(AppRepository appRepository, AccessTokenStore accessTokenStore) {
    this.appRepository = appRepository;
    this.accessTokenStore = accessTokenStore;
  }
}
