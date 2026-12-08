package cn.tolim.brainid.authentication.web;

import java.net.URI;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.web.session.AuthenticatedSession;
import cn.tolim.brainid.authentication.web.session.CurrentSession;
import cn.tolim.brainid.authentication.web.session.SessionService;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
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
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody PasswordLoginRequest request) {
        return created(sessions.login(request.loginName(), request.password(), request.tenantCode()));
    }

    @PostMapping("/sms-code")
    public ResponseEntity<Void> requestSmsCode(@Valid @RequestBody SmsCodeRequest request) {
        sessions.requestLoginCode(CodeChannel.SMS, request.phone());
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping("/sms")
    public ResponseEntity<LoginResponse> loginWithSmsCode(@Valid @RequestBody SmsLoginRequest request) {
        return created(sessions.loginByCode(CodeChannel.SMS, request.phone(), request.code()));
    }

    @PostMapping("/email-code")
    public ResponseEntity<Void> requestEmailCode(@Valid @RequestBody EmailCodeRequest request) {
        sessions.requestLoginCode(CodeChannel.EMAIL, request.email());
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping("/email")
    public ResponseEntity<LoginResponse> loginWithEmailCode(@Valid @RequestBody EmailLoginRequest request) {
        return created(sessions.loginByCode(CodeChannel.EMAIL, request.email(), request.code()));
    }

    private static ResponseEntity<LoginResponse> created(AuthenticatedSession authenticated) {
        return ResponseEntity.created(URI.create(ApiVersion.path("auth/sessions/current")))
                .cacheControl(CacheControl.noStore())
                .body(LoginResponse.from(authenticated));
    }

    @GetMapping("/current")
    public ResponseEntity<SessionResponse> current() {
        CurrentSession current = sessions.current();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(SessionResponse.from(current.session(), current.account(), current.tenantCode()));
    }

    @DeleteMapping("/current")
    public ResponseEntity<Void> logout() {
        sessions.logout();
        return ResponseEntity.noContent().build();
    }
}