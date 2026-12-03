package cn.tolim.brainid.communal.web.tag;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import freemarker.core.Environment;
import freemarker.template.TemplateDirectiveBody;
import freemarker.template.TemplateDirectiveModel;
import freemarker.template.TemplateException;
import freemarker.template.TemplateModel;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.io.IOException;
import java.util.Map;


@FreemarkerTag("locale")
public class LocaleTagDirective implements TemplateDirectiveModel {
    private static final Logger _logger = LoggerFactory.getLogger(LocaleTagDirective.class);

    @SuppressWarnings("rawtypes")
    @Override
    public void execute(Environment env,
                        Map params, TemplateModel[] loopVars, TemplateDirectiveBody body)
            throws TemplateException, IOException {
        HttpServletRequest request = WebContext.getRequest();
        WebApplicationContext webApplicationContext =
                RequestContextUtils.findWebApplicationContext(request);
        String message = "";
        String code = params.get("code") == null ? null : params.get("code").toString();
        String htmlTag = params.get("htmltag") == null ? null : params.get("htmltag").toString();
        _logger.trace("message code {} , htmltag {}", code, htmlTag);

        if (code == null) {
            message = RequestContextUtils.getLocale(request).getLanguage();
        } else if ("global.application.version".equals(code)
                || "application.version".equals(code)) {
            message = WebContext.properties.getProperty("application.formatted-version");
        } else if ("global.logo".equals(code)) {

            if (!message.startsWith("http")) {
                message = request.getContextPath() + message;
            }
        } else if ("global.title".equals(code)
                || "global.consoleTitle".equals(code)) {

        } else {
            try {
                message = webApplicationContext.getMessage(
                        code,
                        null,
                        RequestContextUtils.getLocale(request));
            } catch (Exception e) {
                _logger.error("message code " + code, e);
            }
        }
        env.getOut().append(message);
    }

}
