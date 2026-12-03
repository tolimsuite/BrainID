package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/apps/saml20")
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class SAML20DetailsController {

    private final SamlApplicationService service;

    public SAML20DetailsController(SamlApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/init", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> initialize() {
        return ApiEnvelope.success(service.initialize());
    }

    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> get(@PathVariable String id,
                                                  @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> create(
            @Valid @RequestBody ApplicationDetailsDto request,
            @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> update(
            @Valid @RequestBody ApplicationDetailsDto request,
            @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }
}
