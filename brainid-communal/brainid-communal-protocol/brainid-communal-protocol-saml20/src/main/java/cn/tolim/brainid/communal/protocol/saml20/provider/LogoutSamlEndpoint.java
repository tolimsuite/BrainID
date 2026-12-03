package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.xml.SAML2ValidatorSuite;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.core.LogoutRequest;
import org.opensaml.ws.message.decoder.MessageDecodingException;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

@Tag(name = "2-2-SAML v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class LogoutSamlEndpoint {
    private static final Logger logger = LoggerFactory.getLogger(LogoutSamlEndpoint.class);
    public static final String ENDPOINT = ApiVersion.PREFIX + "/logout/saml";

    @Autowired
    private SamlBindingAdapterFactory bindingAdapterFactory;

    @Autowired
    private SAML2ValidatorSuite validatorSuite;

    @Autowired
    private AppsSaml20DetailsService saml20DetailsService;

    @Operation(summary = "SAML单点注销地址接口", description = "", method = "GET")
    @SuppressWarnings("rawtypes")
    @RequestMapping(value = ENDPOINT, method = RequestMethod.GET)
    public ModelAndView samlRedirectLogout(
            HttpServletRequest request,
            HttpServletResponse response) throws Exception {
        logger.debug("extract SAML Message .");
        StringBuilder logoutUrl = new StringBuilder(ApiVersion.PREFIX + "/force/logout");
        try {
            ExtractRedirectBindingAdapter extractBindingAdapter = bindingAdapterFactory.redirectExtractor();
            SAMLMessageContext discoveryContext = extractBindingAdapter.extractSAMLMessageContext(request);
            LogoutRequest discoveryRequest = requireLogoutRequest(discoveryContext);
            String issuer = requireIssuer(discoveryRequest, discoveryContext);
            AppsSAML20Details saml20Details = findTrustedSaml20Details(issuer);

            extractBindingAdapter.setSaml20Detail(saml20Details);
            extractBindingAdapter.buildSecurityPolicyResolver(
                    saml20Details.getKeyStore(),
                    extractBindingAdapter.getKeyStoreLoader().getKeystoreType());

            SAMLMessageContext messageContext = extractBindingAdapter.extractSAMLMessageContext(request);
            if (!messageContext.isInboundSAMLMessageAuthenticated()) {
                throw new SecurityException("SAML logout redirect signature was not verified.");
            }
            LogoutRequest logoutRequest = requireLogoutRequest(messageContext);
            if (!issuer.equals(requireIssuer(logoutRequest, messageContext))) {
                throw new SecurityException("SAML logout issuer changed during signature verification.");
            }
            logger.debug("validate SAML LogoutRequest .");
            validatorSuite.validate(logoutRequest);
            logger.debug("LogoutRequest ID " + logoutRequest.getID());
            logger.debug("LogoutRequest Issuer " + logoutRequest.getIssuer());
            logger.debug("LogoutRequest IssueInstant " + logoutRequest.getIssueInstant());
            URI destination = SamlDestinationValidator.validate(logoutRequest.getDestination(), request);
            logger.debug("LogoutRequest Destination {}", destination);
            logoutUrl.append("?redirect_uri=").append(
                    URLEncoder.encode(destination.toString(), StandardCharsets.UTF_8));
        } catch (MessageDecodingException | SecurityException | ValidationException e) {
            logger.warn("SAML logout request rejected", e);
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "SAML logout request rejected", e);
        }
        return WebContext.forward(logoutUrl.toString());
    }

    @SuppressWarnings("rawtypes")
    private LogoutRequest requireLogoutRequest(SAMLMessageContext messageContext) throws SecurityException {
        if (!(messageContext.getInboundSAMLMessage() instanceof LogoutRequest logoutRequest)) {
            throw new SecurityException("SAML logout message is not a LogoutRequest.");
        }
        return logoutRequest;
    }

    @SuppressWarnings("rawtypes")
    private String requireIssuer(LogoutRequest logoutRequest, SAMLMessageContext messageContext)
            throws SecurityException {
        String issuer = logoutRequest.getIssuer() == null
                ? null : logoutRequest.getIssuer().getValue();
        String inboundIssuer = messageContext.getInboundMessageIssuer();
        if (StringUtils.isBlank(issuer) || !Objects.equals(issuer, inboundIssuer)) {
            throw new SecurityException("SAML logout issuer is missing or inconsistent.");
        }
        return issuer;
    }

    private AppsSAML20Details findTrustedSaml20Details(String issuer) throws SecurityException {
        List<AppsSAML20Details> matching =
                saml20DetailsService.query(Query.builder().eq("entityId", issuer));
        if (matching == null || matching.size() != 1) {
            throw new SecurityException(
                    "SAML logout issuer does not identify exactly one trusted application.");
        }
        AppsSAML20Details saml20Details = matching.getFirst();
        if (saml20Details.getKeyStore() == null || saml20Details.getKeyStore().length == 0) {
            throw new SecurityException("Trusted SAML application has no verification key store.");
        }
        return saml20Details;
    }

    void setBindingAdapterFactory(SamlBindingAdapterFactory bindingAdapterFactory) {
        this.bindingAdapterFactory = bindingAdapterFactory;
    }

    void setValidatorSuite(SAML2ValidatorSuite validatorSuite) {
        this.validatorSuite = validatorSuite;
    }

    void setSaml20DetailsService(AppsSaml20DetailsService saml20DetailsService) {
        this.saml20DetailsService = saml20DetailsService;
    }

}
