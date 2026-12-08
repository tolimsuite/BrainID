package cn.tolim.brainid.notify.template.persistence;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import cn.tolim.brainid.notify.core.template.LocalizedTemplateStore;
import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import cn.tolim.brainid.notify.core.template.TemplateLocales;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisLocalizedTemplateStore implements LocalizedTemplateStore {

    private final NotificationTemplateMapper templates;

    public MybatisLocalizedTemplateStore(NotificationTemplateMapper templates) {
        this.templates = templates;
    }

    @Override
    public Optional<NotificationTemplate> find(String code, Locale locale) {
        List<String> tags = TemplateLocales.lookupTags(locale);
        Map<String, NotificationTemplate> byTag = templates.selectList(
                        Wrappers.<NotificationTemplateEntity>lambdaQuery()
                                .eq(NotificationTemplateEntity::getCode, code)
                                .in(NotificationTemplateEntity::getLocale, tags))
                .stream()
                .collect(Collectors.toMap(
                        NotificationTemplateEntity::getLocale, MybatisLocalizedTemplateStore::toTemplate));
        for (String tag : tags) {
            NotificationTemplate template = byTag.get(tag);
            if (template != null) {
                return Optional.of(template);
            }
        }
        return Optional.empty();
    }

    private static NotificationTemplate toTemplate(NotificationTemplateEntity entity) {
        return new NotificationTemplate(entity.getSubject(), entity.getBody());
    }
}