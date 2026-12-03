package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import org.springframework.web.servlet.ModelAndView;

import java.time.Instant;

public class FormBasedRedirectAdapter extends AbstractAuthorizeAdapter {

    @Override
    public Object generateInfo() {
        return null;
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        modelAndView.setViewName("authorize/formbased_redirect_submint");
        AppsFormBasedDetails details = (AppsFormBasedDetails) app;

        String password = account.getRelatedPassword();
        if (null == details.getPasswordAlgorithm() || "".equals(details.getPasswordAlgorithm())) {
        } else if (details.getPasswordAlgorithm().indexOf("HEX") > -1) {
            password = DigestUtils.digestHex(account.getRelatedPassword(), details.getPasswordAlgorithm().substring(0, details.getPasswordAlgorithm().indexOf("HEX")));
        } else {
            password = DigestUtils.digestBase64(account.getRelatedPassword(), details.getPasswordAlgorithm());
        }

        modelAndView.addObject("id", details.getId());
        modelAndView.addObject("action", details.getRedirectUri());
        modelAndView.addObject("redirectUri", details.getRedirectUri());
        modelAndView.addObject("loginUrl", details.getLoginUrl());
        modelAndView.addObject("usernameMapping", details.getUsernameMapping());
        modelAndView.addObject("passwordMapping", details.getPasswordMapping());
        modelAndView.addObject("username", account.getRelatedUsername());
        modelAndView.addObject("password", password);
        modelAndView.addObject("timestamp", "" + Instant.now().getEpochSecond());

        if (WebContext.getAttribute("formbased_redirect_submint") == null) {
            modelAndView.setViewName(resolveAuthorizeView(
                    details.getAuthorizeView(), "authorize/formbased_redirect_submint"));
            WebContext.setAttribute("formbased_redirect_submint", "formbased_redirect_submint");
        } else {
            modelAndView.setViewName(resolveAuthorizeView(
                    details.getAuthorizeView(), "authorize/formbased_redirect_post_submint"));
            WebContext.removeAttribute("formbased_redirect_submint");
        }

        if (ConstsBoolean.isTrue(details.getIsExtendAttr())) {
            modelAndView.addObject("extendAttr", details.getExtendAttr());
            modelAndView.addObject("isExtendAttr", true);
        } else {
            modelAndView.addObject("isExtendAttr", false);
        }

        return modelAndView;
    }

}
