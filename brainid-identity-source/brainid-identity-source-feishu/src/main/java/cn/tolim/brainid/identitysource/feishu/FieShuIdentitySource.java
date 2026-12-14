package cn.tolim.brainid.identitysource.feishu;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.identitysource.core.AbstractDefaultIdentitySource;
import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.enums.IdentitySourceEventReceiveType;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.modal.IdentitySourceEventProcessData;
import cn.tolim.brainid.identitysource.feishu.enums.FeiShuEventType;
import cn.tolim.brainid.identitysource.feishu.util.FeiShuEventDecryptUtils;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

@Slf4j
public class FieShuIdentitySource extends AbstractDefaultIdentitySource<FeiShuConfig> {

  public static final String CHALLENGE = "challenge";
  public static final String TOKEN = "token";
  public static final String ENCRYPT = "encrypt";
  public static final String TYPE = "type";
  public static final String USER_ID = "user_id";
  public static final String DEPARTMENT_ID = "open_department_id";
  public static final String HEADER = "header";
  public static final String EVENT_TYPE = "event_type";
  public static final String EVENT = "event";
  public static final String OBJECT = "object";

  @Override
  public Object event(HttpServletRequest request, String body) {
    LocalDateTime eventTime = LocalDateTime.now();
    log.debug(Messages.get("log.identity_source.feishu.event_received", getId()));
    Object result = eventCallBack(eventTime, readPayload(body));
    log.debug(Messages.get("log.identity_source.feishu.event_completed", getId()));
    return result;
  }

  private Object eventCallBack(LocalDateTime eventTime, JsonNode json) {
    JsonNode params = decryptPayload(json);
    String token = getToken(params);
    FeiShuConfig config = getConfig();
    if (!MessageDigest.isEqual(
        config.getVerificationToken().getBytes(StandardCharsets.UTF_8),
        token.getBytes(StandardCharsets.UTF_8))) {
      throw new BrainIdException(
          "feishu_invalid_token",
          Messages.get("error.identity_source.feishu.invalid_token"),
          HttpStatus.UNAUTHORIZED);
    }
    String type = getEventType(params);
    FeiShuEventType eventType;
    try {
      eventType = FeiShuEventType.getType(type);
    } catch (IllegalArgumentException e) {
      throw new BrainIdException(
          e,
          "feishu_unsupported_event",
          Messages.get("error.identity_source.feishu.unsupported_event", type),
          HttpStatus.BAD_REQUEST);
    }
    if (eventType == FeiShuEventType.URL_VERIFICATION) {
      String challenge = params.path(CHALLENGE).asString();
      if (challenge == null || challenge.isBlank()) {
        throw invalidCallback(null);
      }
      return Map.of(CHALLENGE, params.path(CHALLENGE).asString());
    }

    String objectId = getObjectId(params);
    IdentitySourceEventReceiveType receiveType;
    List<?> param;
    if (eventType == FeiShuEventType.USER_ADD_ORG) {
      receiveType = IdentitySourceEventReceiveType.USER_ADD;
      param = getUser(objectId);
    } else if (eventType == FeiShuEventType.USER_MODIFY_ORG) {
      receiveType = IdentitySourceEventReceiveType.USER_MODIFY;
      param = getUser(objectId);
    } else if (eventType == FeiShuEventType.USER_LEAVE_ORG) {
      receiveType = IdentitySourceEventReceiveType.USER_LEAVE;
      param = getIdList(objectId);
    } else if (eventType == FeiShuEventType.ORG_DEPT_CREATE) {
      receiveType = IdentitySourceEventReceiveType.DEPT_CREATE;
      param = getDept(objectId);
    } else if (eventType == FeiShuEventType.ORG_DEPT_MODIFY) {
      receiveType = IdentitySourceEventReceiveType.DEPT_MODIFY;
      param = getDept(objectId);
    } else if (eventType == FeiShuEventType.ORG_DEPT_REMOVE) {
      receiveType = IdentitySourceEventReceiveType.DEPT_REMOVE;
      param = getIdList(objectId);
    } else {
      throw new BrainIdException(
          "feishu_unsupported_event",
          Messages.get("error.identity_source.feishu.unsupported_event", type),
          HttpStatus.BAD_REQUEST);
    }

    IdentitySourceEventProcessData<?> data =
        new IdentitySourceEventProcessData<>(
            getId(), param, IdentitySourceProvider.FEISHU, eventTime, receiveType);
    identitySourceEventPostProcessor.process(data);
    return Map.of();
  }

  private JsonNode readPayload(String body) {
    try {
      JsonNode payload = JsonUtils.readTree(body);
      if (payload == null) {
        throw invalidCallback(null);
      }
      return payload;
    } catch (BrainIdException e) {
      throw e;
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private JsonNode decryptPayload(JsonNode json) {
    try {
      JsonNode encrypted = json.get(ENCRYPT);
      if (encrypted == null) {
        throw invalidCallback(null);
      }
      String decrypted =
          FeiShuEventDecryptUtils.decrypt(getConfig().getEncryptKey(), encrypted.asString());
      JsonNode params = JsonUtils.readTree(decrypted);
      if (params == null) {
        throw invalidCallback(null);
      }
      return params;
    } catch (BrainIdException e) {
      throw invalidCallback(e);
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private String getToken(JsonNode params) {
    try {
      JsonNode tokenNode = params.has(TOKEN) ? params.get(TOKEN) : params.get(HEADER).get(TOKEN);
      return requireText(tokenNode);
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private String getEventType(JsonNode params) {
    try {
      JsonNode typeNode =
          params.has(TYPE) ? params.get(TYPE) : params.get(HEADER).get(EVENT_TYPE);
      return requireText(typeNode);
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private String getObjectId(JsonNode params) {
    try {
      JsonNode object = params.get(EVENT).get(OBJECT);
      String field = object.has(USER_ID) ? USER_ID : DEPARTMENT_ID;
      return requireText(object.get(field));
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private String requireText(JsonNode node) {
    String value = node == null ? null : node.asString();
    if (value == null || value.isBlank()) {
      throw invalidCallback(null);
    }
    return value;
  }

  private BrainIdException invalidCallback(Throwable cause) {
    return new BrainIdException(
        cause,
        "feishu_invalid_callback",
        Messages.get("error.identity_source.feishu.invalid_callback"),
        HttpStatus.BAD_REQUEST);
  }

  public FieShuIdentitySource(
      String id,
      String name,
      FeiShuConfig config,
      IdentitySourceClient identitySourceClient,
      IdentitySourceSyncUserPostProcessor identitySourceSyncUserPostProcessor,
      IdentitySourceSyncDeptPostProcessor identitySourceSyncDeptPostProcessor,
      IdentitySourceEventPostProcessor identitySourceEventPostProcessor) {
    super(
        id,
        name,
        config,
        identitySourceClient,
        identitySourceSyncUserPostProcessor,
        identitySourceSyncDeptPostProcessor,
        identitySourceEventPostProcessor);
  }
}
