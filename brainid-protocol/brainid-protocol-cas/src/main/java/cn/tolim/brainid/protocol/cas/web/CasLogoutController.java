package cn.tolim.brainid.protocol.cas.web;

import cn.tolim.brainid.protocol.cas.service.CasLogoutService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cas")
public class CasLogoutController {

    private final CasLogoutService logoutService;

    public CasLogoutController(CasLogoutService logoutService) {
        this.logoutService = logoutService;
    }

    @GetMapping("/logout")
    public ResponseEntity<Void> logout(@CasQueryParameter("service") String rawService) {
        return logoutService.logout(rawService)
                .map(target -> ResponseEntity.status(HttpStatus.FOUND).location(target).<Void>build())
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}