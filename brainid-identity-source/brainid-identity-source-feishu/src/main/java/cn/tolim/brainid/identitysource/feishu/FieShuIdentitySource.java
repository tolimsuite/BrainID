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
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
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
    Object result = eventCallBack(eventTime, JsonUtils.readTree(body));
    log.debug(Messages.get("log.identity_source.feishu.event_completed", getId()));
    return result;
  }

  private Object eventCallBack(LocalDateTime eventTime, JsonNode json) {
    try {
      FeiShuConfig config = getConfig();
      String decrypted =
          FeiShuEventDecryptUtils.decrypt(config.getEncryptKey(), json.get(ENCRYPT).asString());
      JsonNode params = JsonUtils.readTree(decrypted);
      String token =
          params.has(TOKEN)
              ? params.get(TOKEN).asString()
              : params.get(HEADER).get(TOKEN).asString();
      String type =
          params.has(TYPE)
              ? params.get(TYPE).asString()
              : params.get(HEADER).get(EVENT_TYPE).asString();
      if (!config.getVerificationToken().equals(token)) {
        return Map.of();
      }

      FeiShuEventType eventType = FeiShuEventType.getType(type);
      if (eventType == FeiShuEventType.URL_VERIFICATION) {
        return Map.of(CHALLENGE, params.path(CHALLENGE).asString());
      }

      IdentitySourceEventReceiveType receiveType;
      List<?> param;
      if (eventType == FeiShuEventType.USER_ADD_ORG) {
        receiveType = IdentitySourceEventReceiveType.USER_ADD;
        param = getUser(getId(params, USER_ID));
      } else if (eventType == FeiShuEventType.USER_MODIFY_ORG) {
        receiveType = IdentitySourceEventReceiveType.USER_MODIFY;
        param = getUser(getId(params, USER_ID));
      } else if (eventType == FeiShuEventType.USER_LEAVE_ORG) {
        receiveType = IdentitySourceEventReceiveType.USER_LEAVE;
        param = getIdList(getId(params, USER_ID));
      } else if (eventType == FeiShuEventType.ORG_DEPT_CREATE) {
        receiveType = IdentitySourceEventReceiveType.DEPT_CREATE;
        param = getDept(getId(params, DEPARTMENT_ID));
      } else if (eventType == FeiShuEventType.ORG_DEPT_MODIFY) {
        receiveType = IdentitySourceEventReceiveType.DEPT_MODIFY;
        param = getDept(getId(params, DEPARTMENT_ID));
      } else if (eventType == FeiShuEventType.ORG_DEPT_REMOVE) {
        receiveType = IdentitySourceEventReceiveType.DEPT_REMOVE;
        param = getIdList(getId(params, DEPARTMENT_ID));
      } else {
        throw new IllegalArgumentException(
            Messages.get("error.identity_source.feishu.unsupported_event", type));
      }

      IdentitySourceEventProcessData<?> data =
          new IdentitySourceEventProcessData<>(
              getId(), param, IdentitySourceProvider.FEISHU, eventTime, receiveType);
      identitySourceEventPostProcessor.process(data);
      return Map.of(CHALLENGE, params.path(CHALLENGE).asString());
    } catch (Exception e) {
      log.error(Messages.get("log.identity_source.feishu.event_failed", getId()), e);
      return Map.of();
    }
  }

  private String getId(JsonNode params, String name) {
    return params.get(EVENT).get(OBJECT).get(name).asString();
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
