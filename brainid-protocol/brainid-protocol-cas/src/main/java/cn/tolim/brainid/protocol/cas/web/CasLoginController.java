package cn.tolim.brainid.protocol.cas.web;

import cn.tolim.brainid.protocol.cas.service.CasLoginService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cas")
public class CasLoginController {

    private final CasLoginService loginService;

    public CasLoginController(CasLoginService loginService) {
        this.loginService = loginService;
    }

    @GetMapping("/login")
    public ResponseEntity<Void> login(@CasQueryParameter("service") String rawService) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(loginService.login(rawService))
                .build();
    }
}