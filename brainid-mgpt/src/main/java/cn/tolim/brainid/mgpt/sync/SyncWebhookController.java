package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/config/synchronizers")
public class SyncWebhookController {

    static final String SYNC_TOKEN_HEADER = "X-BrainID-Sync-Token";

    private final SyncWebhookService service;

    public SyncWebhookController(SyncWebhookService service) {
        this.service = service;
    }

    // The endpoint is public and authenticates the synchronizer token inside the service.
    @Operation(summary = "接收同步器事件推送")
    @PostMapping("/{id}/events")
    public ResponseEntity<SyncWebhookViews.SyncEventAccepted> accept(
            @PathVariable String id,
            @RequestHeader(name = SYNC_TOKEN_HEADER, required = false) String token,
            @Valid @RequestBody SyncWebhookViews.SyncEventRequest request) {
        return ResponseEntity.accepted().body(service.accept(id, token, request));
    }

    @Operation(summary = "轮换同步器 Webhook 令牌")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/{id}/webhook-token")
    public SyncWebhookViews.WebhookTokenIssued rotate(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.rotate(id, currentUser);
    }

    @Operation(summary = "查询同步器 Webhook 令牌状态")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/{id}/webhook-token")
    public SyncWebhookViews.WebhookTokenState tokenState(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.tokenState(id, currentUser);
    }
}