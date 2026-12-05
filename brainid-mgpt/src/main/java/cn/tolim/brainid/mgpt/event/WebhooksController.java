package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/events/webhooks")
public class WebhooksController {

    private final WebhookApplicationService service;

    public WebhooksController(WebhookApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public EventViews.Page<WebhookViews.WebhookView> fetch(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(page, size, currentUser);
    }

    @PostMapping
    public ResponseEntity<WebhookViews.WebhookView> create(
            @Valid @RequestBody WebhookViews.WebhookRequest request,
            @CurrentUser UserInfo currentUser) {
        WebhookViews.WebhookView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public WebhookViews.WebhookView update(
            @PathVariable String id,
            @Valid @RequestBody WebhookViews.WebhookRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/test")
    public WebhookViews.WebhookTestResult test(@PathVariable String id,
                                               @CurrentUser UserInfo currentUser) {
        return service.test(id, currentUser);
    }
}