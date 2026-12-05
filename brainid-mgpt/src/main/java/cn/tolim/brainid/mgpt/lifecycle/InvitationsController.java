package cn.tolim.brainid.mgpt.lifecycle;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/invitations")
public class InvitationsController {

    private final InvitationApplicationService service;

    public InvitationsController(InvitationApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public InvitationViews.InvitationPage fetch(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(status, email, page, size, currentUser);
    }

    @PostMapping
    public ResponseEntity<InvitationViews.InvitationCreated> create(
            @Valid @RequestBody InvitationViews.InvitationCreate request,
            @CurrentUser UserInfo currentUser) {
        InvitationViews.InvitationCreated created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> revoke(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.revoke(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}