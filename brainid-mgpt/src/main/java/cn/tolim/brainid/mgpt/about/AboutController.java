package cn.tolim.brainid.mgpt.about;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/about")
public class AboutController {

    private final AboutApplicationService service;

    public AboutController(AboutApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "查询产品版本与后端能力")
    @GetMapping
    public AboutViews.AboutView about() {
        return service.about();
    }
}