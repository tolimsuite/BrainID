package cn.tolim.brainid.mgpt.notification;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.notification.NotificationLog;
import cn.tolim.brainid.communal.data.notification.NotificationLogStore;
import cn.tolim.brainid.communal.data.notification.NotificationService;
import cn.tolim.brainid.communal.data.notification.NotificationTemplate;
import cn.tolim.brainid.communal.data.notification.NotificationTemplateService;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class NotificationApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private final NotificationTemplateService notificationTemplateService;
    private final NotificationService notificationService;
    private final NotificationLogStore notificationLogStore;

    public NotificationApplicationService(NotificationTemplateService notificationTemplateService,
                                          NotificationService notificationService,
                                          NotificationLogStore notificationLogStore) {
        this.notificationTemplateService = notificationTemplateService;
        this.notificationService = notificationService;
        this.notificationLogStore = notificationLogStore;
    }

    public PageResult<NotificationViews.Template> templates(Integer page, Integer size,
                                                            String code, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        String instId = currentUser.getInstId();
        List<NotificationViews.Template> rows = notificationTemplateService
                .page(instId, code, window.offset(), window.size())
                .stream()
                .map(NotificationApplicationService::view)
                .toList();
        long records = notificationTemplateService.count(instId, code);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public NotificationViews.Template createTemplate(NotificationViews.TemplateRequest request,
                                                     UserInfo currentUser) {
        NotificationTemplate created = notificationTemplateService.create(
                currentUser.getInstId(), request.code(), request.channel(), request.locale(),
                request.subject(), request.body(), status(request.status()),
                currentUser.getUsername());
        return view(created);
    }

    public NotificationViews.Template updateTemplate(String id,
                                                     NotificationViews.TemplateRequest request,
                                                     UserInfo currentUser) {
        NotificationTemplate updated = notificationTemplateService.update(id,
                currentUser.getInstId(), request.code(), request.channel(), request.locale(),
                request.subject(), request.body(), status(request.status()));
        return view(updated);
    }

    public void deleteTemplate(String id, UserInfo currentUser) {
        notificationTemplateService.delete(id, currentUser.getInstId());
    }

    public NotificationViews.DeliveryLog testTemplate(String id,
                                                      NotificationViews.TemplateTestRequest request,
                                                      UserInfo currentUser) {
        NotificationTemplate template = notificationTemplateService.find(id,
                currentUser.getInstId());
        Map<String, String> variables = request.variables() == null
                ? Map.of() : request.variables();
        NotificationLog log = notificationService.send(template, request.recipient(), variables);
        return logView(log);
    }

    public PageResult<NotificationViews.DeliveryLog> logs(Integer page, Integer size,
                                                          UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        String instId = currentUser.getInstId();
        List<NotificationViews.DeliveryLog> rows = notificationLogStore
                .page(instId, window.offset(), window.size())
                .stream()
                .map(NotificationApplicationService::logView)
                .toList();
        long records = notificationLogStore.count(instId);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    private static int status(Integer value) {
        return value == null ? DEFAULT_STATUS : value;
    }

    private static NotificationViews.Template view(NotificationTemplate template) {
        return new NotificationViews.Template(template.id(), template.code(),
                template.channel().name(), template.locale(), template.subject(),
                template.body(), template.status(), template.createdBy(),
                template.createdDate());
    }

    private static NotificationViews.DeliveryLog logView(NotificationLog log) {
        return new NotificationViews.DeliveryLog(log.id(), log.channel().name(),
                log.recipient(), log.templateCode(), log.status(), log.error(),
                log.createdDate());
    }
}