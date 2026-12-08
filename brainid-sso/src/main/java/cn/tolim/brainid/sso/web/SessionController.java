package cn.tolim.brainid.sso.web;

import java.net.URI;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.sso.session.AuthenticatedSession;
import cn.tolim.brainid.sso.session.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sessions")
public final class SessionController {

    private final SessionService sessions;

    public SessionController(SessionService sessions) {
        this.sessions = sessions;
    }

    @PostMapping
    public ResponseEntity<PasswordLoginResponse> login(@Valid @RequestBody PasswordLoginRequest request) {
        AuthenticatedSession authenticated = sessions.login(request.loginName(), request.password());
        return ResponseEntity.created(URI.create(ApiVersion.path("auth/sessions/current")))
                .cacheControl(CacheControl.noStore())
                .body(PasswordLoginResponse.from(authenticated));
    }

    @GetMapping("/current")
    public ResponseEntity<SessionResponse> current() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(SessionResponse.from(sessions.current()));
    }

    @DeleteMapping("/current")
    public ResponseEntity<Void> logout() {
        sessions.logout();
        return ResponseEntity.noContent().build();
    }
}