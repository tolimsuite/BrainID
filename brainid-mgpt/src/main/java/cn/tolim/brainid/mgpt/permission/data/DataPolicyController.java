package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/permissions/dataPolicies")
public class DataPolicyController {

    private final DataPolicyApplicationService service;

    public DataPolicyController(DataPolicyApplicationService service) {
        this.service = service;
    }

    @GetMapping("/fetch")
    public DataPolicyPageResponse fetch(
            @Valid @ModelAttribute DataPolicyFetchQuery query,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(query, currentUser);
    }

    @PostMapping("/add")
    public ResponseEntity<DataPolicyView> create(
            @Valid @RequestBody DataPolicyCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        DataPolicyView created = service.create(request, currentUser);
        URI location = URI.create(ApiVersion.PREFIX
                + "/permissions/dataPolicies/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/update")
    public DataPolicyView update(
            @Valid @RequestBody DataPolicyUpdateRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(request, currentUser);
    }

    @DeleteMapping("/delete")
    public ResponseEntity<Void> delete(
            @Valid @ModelAttribute DataPolicyDeleteRequest request,
            @CurrentUser UserInfo currentUser) {
        service.delete(request.ids(), currentUser);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/validate")
    public DataPolicyValidateResponse validate(
            @Valid @RequestBody DataPolicyValidateRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.validate(request, currentUser);
    }
}
