package cn.tolim.brainid.communal.web.i18n;

import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/probe/i18n")
public class LocalizedProbeController {

    private final MessageSource messageSource;

    LocalizedProbeController(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @GetMapping
    LocalizedView read(Locale locale) {
        return new LocalizedView(locale.toLanguageTag(),
                messageSource.getMessage("error.invalid_request", null, locale));
    }

    record LocalizedView(String locale, String message) {
    }
}