package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/permissions/authorizations")
public class AuthorizationSimulationController {

    private final AuthorizationSimulationApplicationService service;

    public AuthorizationSimulationController(
            AuthorizationSimulationApplicationService service) {
        this.service = service;
    }

    @PostMapping("/simulate")
    public AuthorizationSimulationResponse simulate(
            @Valid @RequestBody AuthorizationSimulationRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.simulate(request, currentUser);
    }
}
