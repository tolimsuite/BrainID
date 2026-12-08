package cn.tolim.brainid.notify.core.template;

import java.util.Optional;

public interface TemplateStore {

    Optional<NotificationTemplate> find(String templateCode);
}