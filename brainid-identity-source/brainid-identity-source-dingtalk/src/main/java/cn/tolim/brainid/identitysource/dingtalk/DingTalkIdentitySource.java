package cn.tolim.brainid.identitysource.dingtalk;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.identitysource.core.AbstractDefaultIdentitySource;
import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.enums.IdentitySourceEventReceiveType;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.modal.IdentitySourceEventProcessData;
import cn.tolim.brainid.identitysource.dingtalk.enums.DingTalkEventType;
import cn.tolim.brainid.identitysource.dingtalk.util.DingTalkEventCryptoUtils;
import cn.tolim.brainid.identitysource.dingtalk.util.DingTalkEventCryptoUtils.DingTalkEncryptException;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.servlet.http.HttpServletRequest;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
public class DingTalkIdentitySource extends AbstractDefaultIdentitySource<DingTalkConfig> {

  public static final String ENCRYPT = "encrypt";
  public static final String MSG_SIGNATURE = "msg_signature";
  public static final String TIMESTAMP = "timestamp";
  public static final String NONCE = "nonce";
  public static final String SUCCESS = "success";

  @Override
  public Object event(HttpServletRequest request, String body) {
    LocalDateTime eventTime = LocalDateTime.now();
    Map<String, String> params = getRequestParameters(request);
    String encrypt = getEncryptedPayload(body);
    log.info(Messages.get("log.identity_source.dingtalk.event_received", getId()));
    Object result = eventCallBack(eventTime, params, encrypt);
    log.debug(Messages.get("log.identity_source.dingtalk.event_completed", getId()));
    return result;
  }

  private Object eventCallBack(
      LocalDateTime eventTime, Map<String, String> params, String encrypt) {
    DingTalkConfig config = getConfig();
    String msgSignature = params.get(MSG_SIGNATURE);
    String timeStamp = params.get(TIMESTAMP);
    String nonce = params.get(NONCE);
    DingTalkEventCryptoUtils cryptoUtils;
    String decrypted;
    try {
      cryptoUtils =
          new DingTalkEventCryptoUtils(config.getToken(), config.getAesKey(), config.getAppKey());
      decrypted = cryptoUtils.getDecryptMsg(msgSignature, timeStamp, nonce, encrypt);
    } catch (DingTalkEncryptException e) {
      throw invalidCallback(e);
    }
    DingTalkEventRequest callbackRequest;
    try {
      ObjectMapper mapper =
          JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
      callbackRequest = mapper.readValue(decrypted, DingTalkEventRequest.class);
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
    if (callbackRequest.getEventType() == null) {
      throw invalidCallback(null);
    }
    log.info(
        Messages.get(
            "log.identity_source.dingtalk.processing_event",
            getId(),
            callbackRequest.getEventType().getName()));

    IdentitySourceEventReceiveType eventType = null;
    List<?> param = new ArrayList<>();
    List<String> idList = callbackRequest.getIdList();
    switch (callbackRequest.getEventType()) {
      case CHECK_URL -> {
        break;
      }
      case USER_ADD_ORG -> {
        eventType = IdentitySourceEventReceiveType.USER_ADD;
        param = getData(idList, getIdentitySourceClient()::getUser);
      }
      case USER_MODIFY_ORG, USER_ACTIVE_ORG -> {
        eventType = IdentitySourceEventReceiveType.USER_MODIFY;
        param = getData(idList, getIdentitySourceClient()::getUser);
      }
      case USER_LEAVE_ORG -> {
        eventType = IdentitySourceEventReceiveType.USER_LEAVE;
        param = idList;
      }
      case ORG_DEPT_CREATE -> {
        eventType = IdentitySourceEventReceiveType.DEPT_CREATE;
        param = getData(idList, getIdentitySourceClient()::getDept);
      }
      case ORG_DEPT_MODIFY -> {
        eventType = IdentitySourceEventReceiveType.DEPT_MODIFY;
        param = getData(idList, getIdentitySourceClient()::getDept);
      }
      case ORG_DEPT_REMOVE -> {
        eventType = IdentitySourceEventReceiveType.DEPT_REMOVE;
        param = idList;
      }
      default ->
          throw new BrainIdException(
              "dingtalk_unsupported_event",
              Messages.get(
                  "error.identity_source.dingtalk.unsupported_event",
                  callbackRequest.getEventType()),
              HttpStatus.BAD_REQUEST);
    }
    if (eventType != null) {
      IdentitySourceEventProcessData<?> data =
          new IdentitySourceEventProcessData<>(
              getId(), param, IdentitySourceProvider.DINGTALK, eventTime, eventType);
      identitySourceEventPostProcessor.process(data);
    }
    try {
      return cryptoUtils.getEncryptedMap(SUCCESS);
    } catch (DingTalkEncryptException e) {
      throw new IllegalStateException(
          Messages.get("error.identity_source.dingtalk.invalid_callback"), e);
    }
  }

  private String getEncryptedPayload(String body) {
    if (StringUtils.isBlank(body)) {
      throw invalidCallback(null);
    }
    try {
      JsonNode root = JsonUtils.readTree(body);
      JsonNode encryptNode = root == null ? null : root.get(ENCRYPT);
      if (encryptNode == null || StringUtils.isBlank(encryptNode.asString())) {
        throw invalidCallback(null);
      }
      return encryptNode.asString();
    } catch (BrainIdException e) {
      throw e;
    } catch (RuntimeException e) {
      throw invalidCallback(e);
    }
  }

  private BrainIdException invalidCallback(Throwable cause) {
    return new BrainIdException(
        cause,
        "dingtalk_invalid_callback",
        Messages.get("error.identity_source.dingtalk.invalid_callback"),
        HttpStatus.BAD_REQUEST);
  }

  private <T> List<T> getData(List<String> idList, Function<String, T> function) {
    List<T> list = new ArrayList<>();
    idList.forEach(item -> list.add(function.apply(item)));
    return list;
  }

  private Map<String, String> getRequestParameters(HttpServletRequest request) {
    Map<String, String> params = new HashMap<>(8);
    request
        .getParameterMap()
        .forEach((key, values) -> params.put(key, values.length > 0 ? values[0] : null));
    return params;
  }

  public DingTalkIdentitySource(
      String id,
      String name,
      DingTalkConfig config,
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

  @Data
  public static class DingTalkEventRequest implements Serializable {

    @Serial private static final long serialVersionUID = 856826238722398023L;

    @JsonAlias("CorpId")
    private String corpId;

    @JsonAlias("EventType")
    private DingTalkEventType eventType;

    @JsonAlias("TimeStamp")
    private String timeStamp;

    @JsonAlias({"UserId", "DeptId"})
    private List<String> idList;

    @JsonAlias("OptStaffId")
    private String optStaffId;

    public DingTalkEventRequest() {}
  }
}
