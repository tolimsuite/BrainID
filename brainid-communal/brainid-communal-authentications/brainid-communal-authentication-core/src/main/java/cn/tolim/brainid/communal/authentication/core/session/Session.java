package cn.tolim.brainid.communal.authentication.core.session;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import org.springframework.security.core.Authentication;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class Session implements Serializable {
    public static final int MAX_EXPIRY_DURATION = 60 * 5;
    private static final long serialVersionUID = 9008067569150338296L;
    public String id;

    public LocalDateTime startTimestamp;

    public LocalDateTime lastAccessTime;

    public LocalDateTime expiredTime;

    public Authentication authentication;

    Map<String, VisitedDto> visited = new HashMap<>();

    public Session() {
        super();
        this.id = WebContext.genId();
        ;
        this.startTimestamp = LocalDateTime.now();
        this.lastAccessTime = LocalDateTime.now();
    }

    public Session(String sessionId) {
        super();
        this.id = sessionId;
        this.startTimestamp = LocalDateTime.now();
        this.lastAccessTime = LocalDateTime.now();
    }

    public Session(String sessionId, Authentication authentication) {
        super();
        this.id = sessionId;
        this.authentication = authentication;
        this.startTimestamp = LocalDateTime.now();
        this.lastAccessTime = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String sessionId) {
        this.id = sessionId;
    }

    public LocalDateTime getStartTimestamp() {
        return startTimestamp;
    }

    public void setStartTimestamp(LocalDateTime startTimestamp) {
        this.startTimestamp = startTimestamp;
    }

    public LocalDateTime getLastAccessTime() {
        return lastAccessTime;
    }

    public void setLastAccessTime(LocalDateTime lastAccessTime) {
        this.lastAccessTime = lastAccessTime;
    }

    public LocalDateTime getExpiredTime() {
        return expiredTime;
    }

    public void setExpiredTime(LocalDateTime expiredTime) {
        this.expiredTime = expiredTime;
    }

    public Authentication getAuthentication() {
        return authentication;
    }

    public void setAuthentication(Authentication authentication) {
        this.authentication = authentication;
    }

    public String getUserId() {
        if (authentication != null && authentication.getPrincipal() instanceof SignPrincipal principal) {
            return principal.getUserId();
        }
        return null;
    }

    public String getUsername() {
        if (authentication != null && authentication.getPrincipal() instanceof SignPrincipal principal) {
            return principal.getUsername();
        }
        return null;
    }

    public String getInstId() {
        if (authentication != null && authentication.getPrincipal() instanceof SignPrincipal principal) {
            return principal.getInstId();
        }
        return null;
    }

    public void visited(VisitedDto visited) {
        this.visited.put(visited.getAppId(), visited);
    }

    public Map<String, VisitedDto> getVisited() {
        return visited;
    }

    public void setVisited(Map<String, VisitedDto> visited) {
        this.visited = visited;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Session [id=");
        builder.append(id);
        builder.append(", startTimestamp=");
        builder.append(startTimestamp);
        builder.append(", lastAccessTime=");
        builder.append(lastAccessTime);
        builder.append("]");
        return builder.toString();
    }

}
