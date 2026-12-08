package cn.tolim.brainid.communal.web.cors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/probe/cors")
public class CorsProbeController {

    @GetMapping
    CorsProbeView read() {
        return new CorsProbeView("ok");
    }

    record CorsProbeView(String status) {
    }
}