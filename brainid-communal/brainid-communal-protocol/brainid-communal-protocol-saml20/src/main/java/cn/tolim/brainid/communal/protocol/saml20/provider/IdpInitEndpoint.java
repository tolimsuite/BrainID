package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "2-2-SAML v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class IdpInitEndpoint {
    private static final Logger logger = LoggerFactory.getLogger(IdpInitEndpoint.class);

    @Autowired
    private SamlBindingAdapterFactory bindingAdapterFactory;

    @Autowired
    @Qualifier("keyStoreLoader")
    private KeyStoreLoader keyStoreLoader;

    @Autowired
    private AppsSaml20DetailsService saml20DetailsService;

    private SamlApplicationAccessGuard applicationAccessGuard = SamlApplicationAccessGuard.disabled();

    @Operation(summary = "SAML 2.0 IDP Init接口", description = "传递参数应用ID", method = "GET")
    @GetMapping(value = ApiVersion.PREFIX + "/authz/saml20/idpinit/{appid}")
    public ModelAndView authorizeIdpInit(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable("appid") String appId) throws Exception {
        logger.debug("SAML IDP init , app id is {}", appId);
        AppsSAML20Details saml20Details = saml20DetailsService.get(appId, true);
        WebContext.setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP, saml20Details);
        if (saml20Details == null) {
            logger.error("samlId[{}] Error .", appId);
            throw new Exception();
        }
        if (!applicationAccessGuard.isAllowed(saml20Details.getId())) {
            throw new AccessDeniedException("Application access denied.");
        }

        ExtractBindingAdapter extractBindingAdapter = bindingAdapterFactory.redirectExtractor();
        extractBindingAdapter.setSaml20Detail(saml20Details);
        extractBindingAdapter.buildSecurityPolicyResolver(
                saml20Details.getKeyStore(), keyStoreLoader.getKeystoreType());

        BindingAdapter bindingAdapter = bindingAdapterFactory.postBindingAdapter();

        bindingAdapter.setAuthnRequestInfo(new AuthnRequestInfo());

        bindingAdapter.setExtractBindingAdapter(extractBindingAdapter);

        request.getSession().setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER, bindingAdapter);

        logger.debug("idp init forwarding to assertion :{}", "/authz/saml20/authorize/assertion");

        return WebContext.forward(ApiVersion.PREFIX + "/authz/saml20/authorize/assertion");
    }

    public void setKeyStoreLoader(KeyStoreLoader keyStoreLoader) {
        this.keyStoreLoader = keyStoreLoader;
    }

    public void setBindingAdapterFactory(SamlBindingAdapterFactory bindingAdapterFactory) {
        this.bindingAdapterFactory = bindingAdapterFactory;
    }

    @Autowired
    public void setApplicationAccessGuard(SamlApplicationAccessGuard applicationAccessGuard) {
        this.applicationAccessGuard = applicationAccessGuard;
    }

}
