package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/events")
public class EventsController {

    private final EventApplicationService service;

    public EventsController(EventApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public EventViews.Page<EventViews.EventView> fetch(
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String aggregate,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(eventType, aggregate, from, to, page, size, currentUser);
    }

    @GetMapping("/{id}")
    public EventViews.EventView get(@PathVariable String id,
                                    @CurrentUser UserInfo currentUser) {
        return service.get(id, currentUser);
    }

    @GetMapping("/{id}/deliveries")
    public EventViews.Page<EventViews.DeliveryView> deliveries(
            @PathVariable String id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.deliveries(id, page, size, currentUser);
    }

    @PostMapping("/replay")
    public EventViews.ReplayResult replay(@Valid @RequestBody EventViews.ReplayRequest request,
                                          @CurrentUser UserInfo currentUser) {
        return service.replay(request, currentUser);
    }

    @PostMapping("/verify")
    public EventViews.VerifyResult verify(@CurrentUser UserInfo currentUser) {
        return service.verify(currentUser);
    }
}