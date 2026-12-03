package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import cn.tolim.brainid.communal.protocol.saml20.xml.SAML2ValidatorSuite;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.core.AuthnRequest;
import org.opensaml.ws.message.decoder.MessageDecodingException;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "2-2-SAML v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class SingleSignOnEndpoint {
    private static final Logger logger = LoggerFactory.getLogger(SingleSignOnEndpoint.class);

    @Autowired
    private SamlBindingAdapterFactory bindingAdapterFactory;

    @Autowired
    private SAML2ValidatorSuite validatorSuite;

    @Autowired
    private AppsSaml20DetailsService saml20DetailsService;

    private SamlApplicationAccessGuard applicationAccessGuard = SamlApplicationAccessGuard.disabled();

    @Operation(summary = "SAML 2.0 SP Init接收接口", description = "传递参数应用ID", method = "POST")
    @PostMapping(value = ApiVersion.PREFIX + "/authz/saml20/{appid}")
    public ModelAndView authorizePost(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable("appid") String appId) throws Exception {
        logger.debug("POST SAML Authorize , app id is  {}", appId);
        return extractSAMLRequest(bindingAdapterFactory.postExtractor(), appId, request);
    }

    @Operation(summary = "SAML 2.0 SP Init接收接口", description = "传递参数应用ID", method = "GET")
    @GetMapping(value = ApiVersion.PREFIX + "/authz/saml20/{appid}")
    public ModelAndView authorizeRedirect(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable("appid") String appId) throws Exception {
        logger.debug("GET SAML Authorize , app id is  {}", appId);
        return extractSAMLRequest(bindingAdapterFactory.redirectExtractor(), appId, request);
    }

    public ModelAndView extractSAMLRequest(ExtractBindingAdapter extractBindingAdapter,
                                           String appId,
                                           HttpServletRequest request) throws Exception {
        logger.debug("SAML Redirect Binding , app id is {}", appId);

        extractSaml20Detail(extractBindingAdapter, appId);

        BindingAdapter bindingAdapter = extractSAMLMessageBinding(extractBindingAdapter, request);

        request.getSession().setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER, bindingAdapter);

        return WebContext.forward(ApiVersion.PREFIX + "/authz/saml20/authorize/assertion");
    }

    public void extractSaml20Detail(ExtractBindingAdapter extractBindingAdapter, String samlId) throws Exception {
        AppsSAML20Details saml20Details = saml20DetailsService.get(samlId, true);
        if (saml20Details == null) {
            logger.error("Request SAML APPID [{}] is not exist .", samlId);
            throw new Exception();
        }
        if (!applicationAccessGuard.isAllowed(saml20Details.getId())) {
            throw new AccessDeniedException("Application access denied.");
        }
        WebContext.setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP, saml20Details);

        extractBindingAdapter.setSaml20Detail(saml20Details);
        extractBindingAdapter.buildSecurityPolicyResolver(
                saml20Details.getKeyStore(),
                extractBindingAdapter.getKeyStoreLoader().getKeystoreType());
    }

    @SuppressWarnings("rawtypes")
    public void extractSAMLMessage(ExtractBindingAdapter extractBindingAdapter,
                                   HttpServletRequest request) throws Exception {
        extractSAMLMessageBinding(extractBindingAdapter, request);
    }

    private BindingAdapter extractSAMLMessageBinding(ExtractBindingAdapter extractBindingAdapter,
                                                     HttpServletRequest request) throws Exception {

        SAMLMessageContext messageContext;
        logger.debug("extract SAML Message .");

        try {
            messageContext = extractBindingAdapter.extractSAMLMessageContext(request);
            logger.debug("validate SAML AuthnRequest .");
            AuthnRequest authnRequest = (AuthnRequest) messageContext.getInboundSAMLMessage();
            logger.debug("AuthnRequest ProtocolBinding {}", authnRequest.getProtocolBinding());
            logger.debug("InboundSAMLMessage Id {}", messageContext.getInboundSAMLMessageId());
            logger.debug("AuthnRequest AssertionConsumerServiceURL {}", authnRequest.getAssertionConsumerServiceURL());
            logger.debug("InboundMessage Issuer {}", messageContext.getInboundMessageIssuer());
            logger.debug("InboundSAMLMessage IssueInstant {}", messageContext.getInboundSAMLMessageIssueInstant());
            logger.debug("InboundSAMLMessage RelayState {}", messageContext.getRelayState());
            logger.debug("AuthnRequest isPassive {}", authnRequest.isPassive());
            logger.debug("AuthnRequest ForceAuthn {}", authnRequest.isForceAuthn());

            validatorSuite.validate(authnRequest);

            BindingAdapter bindingAdapter = bindingAdapterFactory.postBindingAdapter();
            logger.debug("Authz POST Binding is  use Post .");

            AuthnRequestInfo authnRequestInfo = new AuthnRequestInfo(
                    authnRequest.getAssertionConsumerServiceURL(),
                    authnRequest.getID());

            logger.debug("AuthnRequest vefified.  Forwarding to AuthnResponder {}", authnRequestInfo);

            bindingAdapter.setAuthnRequestInfo(authnRequestInfo);

            bindingAdapter.setExtractBindingAdapter(extractBindingAdapter);

            String relayState = request.getParameter("RelayState");
            if (relayState != null) {
                bindingAdapter.setRelayState(relayState);
                logger.debug("RelayState : {}", relayState);
            }
            return bindingAdapter;

        } catch (MessageDecodingException | SecurityException | ValidationException e1) {
            logger.error("Exception decoding SAML Message", e1);
            throw new SecurityException("SAML AuthnRequest validation failed.", e1);
        }
    }

    public void setValidatorSuite(SAML2ValidatorSuite validatorSuite) {
        this.validatorSuite = validatorSuite;
    }

    public void setBindingAdapterFactory(SamlBindingAdapterFactory bindingAdapterFactory) {
        this.bindingAdapterFactory = bindingAdapterFactory;
    }

    @Autowired
    public void setApplicationAccessGuard(SamlApplicationAccessGuard applicationAccessGuard) {
        this.applicationAccessGuard = applicationAccessGuard;
    }

}
