package cn.tolim.brainid.authentication.web;

import cn.tolim.brainid.authentication.web.password.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/password-reset")
public final class PasswordResetController {

    private final PasswordResetService passwordReset;

    public PasswordResetController(PasswordResetService passwordReset) {
        this.passwordReset = passwordReset;
    }

    @PostMapping("/code")
    public ResponseEntity<Void> requestCode(@Valid @RequestBody PasswordResetCodeRequest request) {
        passwordReset.requestCode(request.channel().codeChannel(), request.subject());
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping
    public ResponseEntity<Void> reset(@Valid @RequestBody PasswordResetRequest request) {
        passwordReset.reset(
                request.channel().codeChannel(), request.subject(), request.code(), request.newPassword());
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}