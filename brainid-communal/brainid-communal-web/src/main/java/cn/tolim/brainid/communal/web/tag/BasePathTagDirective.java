package cn.tolim.brainid.communal.web.tag;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import freemarker.core.Environment;
import freemarker.template.TemplateDirectiveBody;
import freemarker.template.TemplateDirectiveModel;
import freemarker.template.TemplateException;
import freemarker.template.TemplateModel;

import java.io.IOException;
import java.util.Map;


@FreemarkerTag("basePath")
public class BasePathTagDirective implements TemplateDirectiveModel {

    @Override
    @SuppressWarnings("rawtypes")
    public void execute(Environment env, Map params, TemplateModel[] loopVars, TemplateDirectiveBody body)
            throws TemplateException, IOException {

        env.getOut().append(WebContext.getContextPath(true));

    }

}
