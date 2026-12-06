package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.springframework.web.servlet.ModelAndView;

public class FormBasedNeteaseNoteYoudaoAdapter extends AbstractAuthorizeAdapter {
    @Override
    public Object generateInfo() {
        return null;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        throw new UnsupportedOperationException(
                "Youdao note OAuth is retired because the provider requires MD5.");
    }

}
