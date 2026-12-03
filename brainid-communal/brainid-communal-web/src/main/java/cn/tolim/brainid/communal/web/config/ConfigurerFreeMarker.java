package cn.tolim.brainid.communal.web.config;

import cn.tolim.brainid.communal.web.tag.FreemarkerTag;
import freemarker.template.Configuration;
import freemarker.template.TemplateException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ConfigurerFreeMarker implements ApplicationContextAware {
    private static final Logger _logger = LoggerFactory.getLogger(ConfigurerFreeMarker.class);

    ApplicationContext applicationContext;

    @Autowired
    Configuration configuration;

    @PostConstruct
    public void setSharedVariable() throws TemplateException {
        Map<String, Object> map = this.applicationContext.getBeansWithAnnotation(FreemarkerTag.class);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            configuration.setSharedVariable(entry.getKey(), entry.getValue());
            _logger.trace("FreeMarker Template {}", entry.getKey());
        }

    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;

    }

}
