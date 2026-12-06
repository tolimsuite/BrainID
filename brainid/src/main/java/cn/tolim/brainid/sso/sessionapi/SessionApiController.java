package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "会话 API")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/session")
public class SessionApiController {

    static final String TOKEN_HEADER = "X-Session-Token";

    private final SessionApiService sessionApiService;

    public SessionApiController(SessionApiService sessionApiService) {
        this.sessionApiService = sessionApiService;
    }

    @Operation(summary = "创建会话意图", operationId = "sessionCreate")
    @PostMapping
    public ResponseEntity<SessionApiViews.Created> create(
            @Valid @RequestBody SessionApiViews.CreateRequest request) {
        SessionApiViews.Created created = sessionApiService.create(request);
        return ResponseEntity.created(
                        URI.create(ApiVersion.PREFIX + "/session/" + created.sessionId()))
                .body(created);
    }

    @Operation(summary = "设置会话认证因子", operationId = "sessionChallenge")
    @PostMapping("/{sessionId}/challenge")
    public SessionApiViews.Challenge challenge(
            @PathVariable String sessionId,
            @RequestHeader(name = TOKEN_HEADER, required = false) String sessionToken,
            @Valid @RequestBody SessionApiViews.ChallengeRequest request) {
        return sessionApiService.challenge(sessionId, sessionToken, request);
    }

    @Operation(summary = "提交认证因子响应并建立会话", operationId = "sessionSubmit")
    @PostMapping("/{sessionId}")
    public SessionApiViews.Established submit(
            @PathVariable String sessionId,
            @RequestHeader(name = TOKEN_HEADER, required = false) String sessionToken,
            @Valid @RequestBody SessionApiViews.SubmitRequest request) {
        return sessionApiService.submit(sessionId, sessionToken, request);
    }

    @Operation(summary = "读取会话状态", operationId = "sessionGet")
    @GetMapping("/{sessionId}")
    public SessionApiViews.SessionView get(
            @PathVariable String sessionId,
            @RequestHeader(name = TOKEN_HEADER, required = false) String sessionToken,
            HttpServletRequest request) {
        return sessionApiService.get(sessionId, sessionToken, currentUser(request));
    }

    @Operation(summary = "结束会话", operationId = "sessionDelete")
    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> delete(
            @PathVariable String sessionId,
            @RequestHeader(name = TOKEN_HEADER, required = false) String sessionToken,
            HttpServletRequest request) {
        sessionApiService.delete(sessionId, sessionToken, currentUser(request));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "分页列出本机构活跃会话", operationId = "sessionList")
    @GetMapping
    public SessionApiViews.SessionPage list(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return sessionApiService.list(currentUser, page, size);
    }

    private static UserInfo currentUser(HttpServletRequest request) {
        Object authentication = request.getSession().getAttribute(WebConstants.AUTHENTICATION);
        return authentication instanceof Authentication current
                ? AuthorizationUtils.getUserInfo(current) : null;
    }
}