package cn.tolim.brainid.mgt.endpoint.session;

import static cn.tolim.brainid.communal.constant.SessionConstants.SESSION_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.core.security.session.ClusterSessionRegistryImpl;
import cn.tolim.brainid.core.security.session.Session;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.Data;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Session management")
@RestController
@RequestMapping(value = SESSION_PATH)
public class SessionManageEndpoint {

  private static final String USERNAME_PARAMETER = "username";

  private final SsoSessionManager ssoSessionManager;

  public SessionManageEndpoint(SsoSessionManager ssoSessionManager) {
    this.ssoSessionManager = ssoSessionManager;
  }

  @Operation(summary = "List online sessions")
  @GetMapping("/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<OnlineSession>> list(HttpServletRequest req) {
    List<OnlineSession> list = new ArrayList<>();
    List<Object> principals;
    SessionRegistry registry = ApplicationContextHelp.getBean(SessionRegistry.class);
    if (registry instanceof ClusterSessionRegistryImpl) {
      if (StringUtils.isNoneBlank(req.getParameter(USERNAME_PARAMETER))) {
        principals =
            ((ClusterSessionRegistryImpl<?>) (registry))
                .getSessionList(req.getParameter(USERNAME_PARAMETER));
      } else {
        principals = registry.getAllPrincipals();
      }
      principals.forEach(principal -> {
        if (principal instanceof Session session) {
          if (!session.getSessionId().equals(req.getSession(false).getId())) {
            OnlineSession user = toOnlineSession(session);
            String userType = req.getParameter("userType");
            if (StringUtils.isEmpty(userType) || user.getUserType().equals(userType)) {
              list.add(user);
            }
          }
        }
      });
    }
    return ApiRestResult.<List<OnlineSession>>builder().result(list).build();
  }

  @Lock
  @Operation(summary = "Terminate sessions")
  @Audit(type = EventType.DOWN_LINE_SESSION)
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  @DeleteMapping("/remove")
  public ApiRestResult<Boolean> remove(HttpServletRequest req, HttpServletResponse resp) {
    String sessionIds = req.getParameter("sessionIds");
    if (!StringUtils.isNoneBlank(sessionIds)) {
      ApiRestResult<Boolean> error =
          ApiRestResult.err(Messages.get("error.mgt.session.id_required"), "400");
      HttpResponseUtils.flushResponseJson(resp, HttpStatus.OK.value(), error);
      return error;
    }
    SessionRegistry registry = ApplicationContextHelp.getBean(SessionRegistry.class);
    String[] ids = sessionIds.split(",");
    String currentSessionId = req.getSession(false).getId();
    Set<String> usernames = new HashSet<>();
    Arrays.stream(ids)
        .map(String::trim)
        .filter(StringUtils::isNotBlank)
        .filter(id -> !currentSessionId.equals(id))
        .forEach(
            id -> {
              SessionInformation session = registry.getSessionInformation(id);
              if (Objects.isNull(session)) {
                return;
              }
              Object principal = session.getPrincipal();
              if (principal instanceof String username && StringUtils.isNotBlank(username)) {
                usernames.add(username);
              }
              AuditContext.setTarget(
                  Target.builder().id(id).name("").type(TargetType.SESSION).build());
              registry.removeSessionInformation(id);
            });
    usernames.forEach(
        username -> {
          ssoSessionManager.terminateUserSessions(username);
          registry.getAllSessions(username, false).stream()
              .map(SessionInformation::getSessionId)
              .filter(id -> !currentSessionId.equals(id))
              .forEach(registry::removeSessionInformation);
        });
    return ApiRestResult.ok();
  }

  private OnlineSession toOnlineSession(Session session) {
    if (session == null) {
      return null;
    }
    OnlineSession onlineSession = new OnlineSession();
    onlineSession.setId(session.getId());
    onlineSession.setUsername(session.getUsername());
    onlineSession.setSessionId(session.getSessionId());
    onlineSession.setGeoLocation(session.getGeoLocation());
    onlineSession.setUserAgent(session.getUserAgent());
    onlineSession.setAuthType(session.getAuthenticationProvider());
    onlineSession.setUserType(session.getUserType().getType());
    onlineSession.setLoginTime(session.getAuthenticationTime());
    onlineSession.setLastRequest(session.getLastRequestTime());
    return onlineSession;
  }

  @Data
  @Accessors(chain = true)
  public static class OnlineSession implements Serializable {

    @Serial private static final long serialVersionUID = 8227098865368453321L;

    private String id;

    private String username;

    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    private GeoLocation geoLocation;

    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    private UserAgent userAgent;

    private String authType;

    private String userType;

    @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
    private LocalDateTime loginTime;

    @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
    private LocalDateTime lastRequest;

    private String sessionId;
  }
}
