package cn.tolim.brainid.notify.core.template;

import java.util.Locale;
import java.util.Optional;

public interface TemplateProvider {

    Optional<NotificationTemplate> find(String code, Locale locale);
}