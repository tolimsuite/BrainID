package cn.tolim.brainid.mgpt.eventsourcing;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/eventsourcing")
public class EventsourcingController {

    private final EventsourcingApplicationService service;

    public EventsourcingController(EventsourcingApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询领域事件流")
    @GetMapping("/events")
    public EventsourcingViews.Page<EventsourcingViews.EventView> events(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String aggregateType,
            @RequestParam(required = false) String aggregateId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.events(instId, aggregateType, aggregateId, eventType, page, size,
                currentUser);
    }

    @Operation(summary = "查询聚合的事件历史")
    @GetMapping("/aggregates/{aggregateType}/{aggregateId}/events")
    public EventsourcingViews.AggregateHistory aggregateEvents(
            @PathVariable String aggregateType,
            @PathVariable String aggregateId,
            @CurrentUser UserInfo currentUser) {
        return service.aggregateEvents(aggregateType, aggregateId, currentUser);
    }

    @Operation(summary = "读取聚合快照状态")
    @GetMapping("/aggregates/{aggregateType}/{aggregateId}/state")
    public EventsourcingViews.AggregateState aggregateState(
            @PathVariable String aggregateType,
            @PathVariable String aggregateId,
            @CurrentUser UserInfo currentUser) {
        return service.aggregateState(aggregateType, aggregateId, currentUser);
    }

    @Operation(summary = "查询投影进度")
    @GetMapping("/projections")
    public EventsourcingViews.ProjectionSummary projections(@CurrentUser UserInfo currentUser) {
        return service.projections(currentUser);
    }

    @Operation(summary = "引导回填存量数据事件")
    @PostMapping("/bootstrap")
    public EventsourcingViews.BootstrapResult bootstrap(@CurrentUser UserInfo currentUser) {
        return service.bootstrap(currentUser);
    }

    @Operation(summary = "重放投影")
    @PostMapping("/projections/{name}/replay")
    public EventsourcingViews.ReplayResult replay(
            @PathVariable String name,
            @Valid @RequestBody EventsourcingViews.ReplayRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.replay(name, request, currentUser);
    }

    @Operation(summary = "重建聚合快照")
    @PostMapping("/aggregates/{aggregateType}/{aggregateId}/rebuild")
    public EventsourcingViews.RebuildResult rebuild(
            @PathVariable String aggregateType,
            @PathVariable String aggregateId,
            @Valid @RequestBody EventsourcingViews.RebuildRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.rebuild(aggregateType, aggregateId, request, currentUser);
    }
}