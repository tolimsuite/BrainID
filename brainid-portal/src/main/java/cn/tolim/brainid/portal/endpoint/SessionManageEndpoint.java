package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.communal.constant.SessionConstants.SESSION_PATH;
import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.core.security.session.ClusterSessionRegistryImpl;
import cn.tolim.brainid.core.security.session.Session;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Data;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Session management")
@RestController
@RequestMapping(value = SESSION_PATH)
public class SessionManageEndpoint {

  private final SessionRegistry sessionRegistry;

  public SessionManageEndpoint(SessionRegistry sessionRegistry) {
    this.sessionRegistry = sessionRegistry;
  }

  @Operation(summary = "List online sessions")
  @GetMapping("/list")
  public ApiRestResult<List<OnlineSession>> list(HttpServletRequest req) {
    List<OnlineSession> list = new ArrayList<>();
    if (sessionRegistry instanceof ClusterSessionRegistryImpl) {
      List<SessionInformation> sessions =
          sessionRegistry.getAllSessions(SecurityUtils.getCurrentUser(), false);
      String sessionId = req.getSession(false).getId();
      List<String> sessionIds =
          sessions.stream()
              .map(SessionInformation::getSessionId)
              .filter(id -> !id.equals(sessionId))
              .toList();
      List<Session> details =
          ((ClusterSessionRegistryImpl<?>) sessionRegistry).getSessionList(sessionIds);
      details.forEach(session -> list.add(toOnlineSession(session)));
    }
    return ApiRestResult.<List<OnlineSession>>builder().result(list).build();
  }

  @Operation(summary = "Terminate sessions")
  @Audit(type = EventType.DOWN_LINE_SESSION)
  @DeleteMapping("/remove")
  public ApiRestResult<Boolean> remove(HttpServletRequest req) {
    String sessionIds = req.getParameter("sessionIds");
    if (StringUtils.isBlank(sessionIds)) {
      throw new BrainIdException(
          Messages.get("error.portal.session.id_required"), HttpStatus.BAD_REQUEST);
    }
    Set<String> ownedSessionIds =
        sessionRegistry.getAllSessions(SecurityUtils.getCurrentUser(), false).stream()
            .map(SessionInformation::getSessionId)
            .collect(Collectors.toSet());
    HttpSession currentSession = req.getSession(false);
    String currentSessionId = currentSession == null ? null : currentSession.getId();
    String[] ids = sessionIds.split(",");
    Arrays.stream(ids)
        .map(String::trim)
        .filter(StringUtils::isNotBlank)
        .forEach(id -> {
          if (!id.equals(currentSessionId) && ownedSessionIds.contains(id)) {
            SessionInformation session = sessionRegistry.getSessionInformation(id);
            if (session == null) {
              return;
            }
            AuditContext.setTarget(
                Target.builder().id(id).name("").type(TargetType.SESSION).build());
            session.expireNow();
          }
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
    onlineSession.setLoginTime(session.getAuthenticationTime());
    onlineSession.setLastRequest(session.getLastRequestTime());
    return onlineSession;
  }
}

@Data
@Accessors(chain = true)
class OnlineSession implements Serializable {

  @Serial private static final long serialVersionUID = 8227098865368453321L;

  private String id;

  private String username;

  @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
  private GeoLocation geoLocation;

  @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
  private UserAgent userAgent;

  private String authType;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime loginTime;

  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime lastRequest;

  private String sessionId;
}
