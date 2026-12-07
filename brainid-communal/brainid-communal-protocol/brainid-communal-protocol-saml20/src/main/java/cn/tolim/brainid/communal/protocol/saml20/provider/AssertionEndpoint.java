package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.EndpointGenerator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.opensaml.messaging.encoder.MessageEncodingException;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import java.util.HashMap;

@ConditionalOnProtocolEndpoints
@Controller
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class AssertionEndpoint {
    private static final Logger logger = LoggerFactory.getLogger(AssertionEndpoint.class);

    @Autowired
    @Qualifier("endpointGenerator")
    EndpointGenerator endpointGenerator;

    @Autowired
    @Qualifier("authnResponseGenerator")
    AuthnResponseGenerator authnResponseGenerator;

    private SamlApplicationAccessGuard applicationAccessGuard = SamlApplicationAccessGuard.disabled();

    @RequestMapping(value = ApiVersion.PREFIX + "/authz/saml20/authorize/assertion")
    public ModelAndView assertion(
            HttpServletRequest request,
            HttpServletResponse response,
            @CurrentUser UserInfo currentUser) throws Exception {
        logger.debug("saml20 assertion start.");
        BindingAdapter bindingAdapter = (BindingAdapter) request.getSession().getAttribute(
                WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER);
        logger.debug("saml20 assertion get session samlv20Adapter {}", bindingAdapter);
        AppsSAML20Details saml20Details = bindingAdapter.getSaml20Details();
        logger.debug("saml20Details {}", saml20Details.getExtendAttr());
        AuthnRequestInfo authnRequestInfo = bindingAdapter.getAuthnRequestInfo();

        if (authnRequestInfo == null) {
            logger.warn("Could not find AuthnRequest on the request.  Responding with SC_FORBIDDEN.");
            throw new Exception();
        }
        if (!applicationAccessGuard.isAllowed(saml20Details.getId())) {
            throw new AccessDeniedException("Application access denied.");
        }

        logger.debug("AuthnRequestInfo: {}", authnRequestInfo);
        HashMap<String, String> attributeMap = new HashMap<>();
        attributeMap.put(WebConstants.ONLINE_TICKET_NAME, AuthorizationUtils.getPrincipal().getSessionId());

        Response authResponse = authnResponseGenerator.generateAuthnResponse(
                saml20Details,
                authnRequestInfo,
                attributeMap,
                bindingAdapter,
                currentUser);

        Endpoint endpoint = endpointGenerator.generateEndpoint(saml20Details.getSpAcsUrl());

        request.getSession().removeAttribute(AuthnRequestInfo.class.getName());

        try {
            return bindingAdapter.sendSAMLMessage(authResponse, endpoint);
        } catch (MessageEncodingException mee) {
            logger.error("Exception encoding SAML message", mee);
            throw new Exception(mee);
        }
    }

    @Autowired
    public void setApplicationAccessGuard(SamlApplicationAccessGuard applicationAccessGuard) {
        this.applicationAccessGuard = applicationAccessGuard;
    }

}
