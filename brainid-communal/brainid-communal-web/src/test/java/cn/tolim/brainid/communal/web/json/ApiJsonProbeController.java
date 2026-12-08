package cn.tolim.brainid.communal.web.json;

import java.time.Instant;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/probe/json")
public class ApiJsonProbeController {

    @GetMapping
    ApiJsonView read() {
        return new ApiJsonView(9007199254740993L, 42L, Instant.parse("2026-01-02T03:04:05Z"));
    }

    record ApiJsonView(Long id, long count, Instant createdAt) {
    }
}