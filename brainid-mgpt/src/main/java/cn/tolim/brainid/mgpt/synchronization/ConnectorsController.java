package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/config/connectors")
public class ConnectorsController {

    private final SynchronizationApplicationService service;

    public ConnectorsController(SynchronizationApplicationService service) {
        this.service = service;
    }

    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<SynchronizationViews.Connector>> fetch(
            @ModelAttribute ConnectorQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.connectors(query, currentUser));
    }

    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<SynchronizationViews.Connector> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.connector(id, currentUser));
    }

    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(
            @Valid @RequestBody SynchronizationViews.Connector request,
            @CurrentUser UserInfo currentUser) {
        service.createConnector(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody SynchronizationViews.Connector request,
            @CurrentUser UserInfo currentUser) {
        service.updateConnector(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.deleteConnectors(ids, currentUser);
        return ApiEnvelope.success();
    }
}
