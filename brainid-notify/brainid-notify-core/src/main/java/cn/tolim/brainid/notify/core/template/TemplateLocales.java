package cn.tolim.brainid.notify.core.template;

import java.util.List;
import java.util.Locale;

public final class TemplateLocales {

    // BCP 47 tag of Locale.ROOT, stored as the default template locale
    public static final String DEFAULT_TAG = "und";

    public static List<String> lookupTags(Locale locale) {
        if (locale == null) {
            throw new IllegalArgumentException("locale must not be null");
        }
        String tag = locale.toLanguageTag();
        if (DEFAULT_TAG.equals(tag)) {
            return List.of(DEFAULT_TAG);
        }
        String language = locale.getLanguage();
        if (tag.equals(language)) {
            return List.of(language, DEFAULT_TAG);
        }
        return List.of(tag, language, DEFAULT_TAG);
    }

    private TemplateLocales() {
    }
}