package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.springframework.web.servlet.ModelAndView;

public class FormBasedNetease163EmailAdapter extends AbstractAuthorizeAdapter {

    @Override
    public String generateInfo() {
        return null;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        modelAndView.setViewName("authorize/formbased_163email_oauth_submint");
        AppsFormBasedDetails details = (AppsFormBasedDetails) app;
        modelAndView.addObject("username", account.getRelatedUsername().substring(account.getRelatedUsername().indexOf("@")));
        modelAndView.addObject("email", account.getRelatedUsername());
        modelAndView.addObject("password", account.getRelatedPassword());

        if (ConstsBoolean.isTrue(details.getIsExtendAttr())) {
            modelAndView.addObject("extendAttr", details.getExtendAttr());
            modelAndView.addObject("isExtendAttr", true);
        } else {
            modelAndView.addObject("isExtendAttr", false);
        }

        modelAndView.addObject("action", details.getRedirectUri());
        modelAndView.addObject("usernameMapping", details.getUsernameMapping());
        modelAndView.addObject("passwordMapping", details.getPasswordMapping());
        return modelAndView;
    }

}
